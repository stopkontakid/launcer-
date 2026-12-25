package com.example.feature.home

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.GameProfileEntity
import com.example.data.local.LaunchRecordEntity
import com.example.data.local.SaveBackupEntity
import com.example.data.model.AppearanceSettings
import com.example.data.model.IsoAccessStatus
import com.example.data.repository.AppContainer
import com.example.integration.emulator.EmulatorRegistry
import com.example.integration.emulator.EmulatorStatusSnapshot
import com.example.integration.emulator.LaunchResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val settings: AppearanceSettings = AppearanceSettings(),
    val activeGame: GameProfileEntity? = null,
    val totalGames: Int = 0,
    val latestBackup: SaveBackupEntity? = null,
    val backupCount: Int = 0,
    val emulatorStatus: EmulatorStatusSnapshot? = null,
    val latestLaunch: LaunchRecordEntity? = null,
    val launchSheet: LaunchSheetState? = null,
    val statusBanner: String? = null
)

sealed interface LaunchSheetState {
    data class ManualHandoff(
        val title: String,
        val reason: String,
        val steps: List<String>,
        val emulatorId: String
    ) : LaunchSheetState

    data class Error(
        val title: String,
        val reason: String,
        val recoveryLabel: String,
        val recoveryAction: RecoveryAction
    ) : LaunchSheetState
}

enum class RecoveryAction {
    OPEN_LIBRARY,
    OPEN_EMULATOR_CENTER,
    RELINK_ISO
}

class HomeViewModel(
    private val context: Context,
    private val container: AppContainer
) : ViewModel() {

    private val _launchSheet = MutableStateFlow<LaunchSheetState?>(null)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _emulatorTick = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = combine(
        container.preferences.settingsFlow,
        container.gameRepository.allProfiles,
        container.saveRepository.allBackups,
        container.emulatorRepository.latestLaunch,
        combine(_launchSheet, _statusBanner, _emulatorTick) { sheet, banner, tick ->
            Triple(sheet, banner, tick)
        }
    ) { settings, games, saves, latestLaunch, (sheet, banner, _) ->
        val activeGame = games.firstOrNull { it.id == settings.activeGameId } ?: games.firstOrNull()
        val adapter = EmulatorRegistry.getAdapter(settings.activeEmulatorId)
        val emulatorSnapshot = adapter.inspectStatus(context)
        val latestBackup = if (activeGame != null) {
            saves.firstOrNull { it.gameProfileId == activeGame.id } ?: saves.firstOrNull()
        } else {
            saves.firstOrNull()
        }
        HomeUiState(
            settings = settings,
            activeGame = activeGame,
            totalGames = games.size,
            latestBackup = latestBackup,
            backupCount = saves.size,
            emulatorStatus = emulatorSnapshot,
            latestLaunch = latestLaunch,
            launchSheet = sheet,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun refreshEmulatorStatus() {
        _emulatorTick.value += 1
    }

    fun dismissLaunchSheet() {
        _launchSheet.value = null
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun importIsoUri(uri: Uri) {
        viewModelScope.launch {
            val persisted = container.documentManager.takePersistableReadPermission(uri)
            val details = container.documentManager.inspectDocument(uri.toString())
            val isoMeta = container.documentManager.inspectIsoMetadata(uri.toString())
            val defaultName = if (details.fileName.contains("downhill", ignoreCase = true)) {
                "Downhill Domination"
            } else {
                details.fileName.substringBeforeLast('.').ifBlank { "Downhill Domination" }
            }
            val newId = container.gameRepository.insert(
                GameProfileEntity(
                    displayName = defaultName,
                    isoUri = details.uri,
                    fileName = details.fileName,
                    fileSizeBytes = details.fileSizeBytes,
                    storageLocation = details.storageLocation,
                    detectedSerial = isoMeta.serial,
                    detectedRegion = isoMeta.region,
                    accessStatus = details.accessStatus.name,
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
            container.preferences.setActiveGameId(newId)
            _statusBanner.value = buildString {
                append("Added ${details.fileName}")
                if (isoMeta.serial != null) append(" (${isoMeta.serial})")
                if (!persisted) append(" • Temporary URI permission")
            }
        }
    }

    fun playActiveGame() {
        val state = uiState.value
        val game = state.activeGame
        if (game == null) {
            _launchSheet.value = LaunchSheetState.Error(
                title = "No Game Selected",
                reason = "Link a Downhill Domination .iso file before launching.",
                recoveryLabel = "Open Library",
                recoveryAction = RecoveryAction.OPEN_LIBRARY
            )
            return
        }

        viewModelScope.launch {
            val details = container.documentManager.inspectDocument(game.isoUri)
            container.gameRepository.update(
                game.copy(
                    fileSizeBytes = if (details.fileSizeBytes > 0L) details.fileSizeBytes else game.fileSizeBytes,
                    accessStatus = details.accessStatus.name,
                    lastCheckedAt = System.currentTimeMillis()
                )
            )

            if (details.accessStatus != IsoAccessStatus.READY) {
                val msg = when (details.accessStatus) {
                    IsoAccessStatus.PERMISSION_REVOKED ->
                        "Android revoked read access to this ISO. Relink the file to restore permission."
                    else ->
                        "The linked ISO file could not be found at ${game.storageLocation}."
                }
                container.emulatorRepository.recordLaunch(
                    gameProfileId = game.id,
                    emulatorId = state.settings.activeEmulatorId,
                    launchMode = "PRECHECK",
                    success = false,
                    message = msg
                )
                _launchSheet.value = LaunchSheetState.Error(
                    title = if (details.accessStatus == IsoAccessStatus.PERMISSION_REVOKED) {
                        "File Access Revoked"
                    } else {
                        "ISO File Missing"
                    },
                    reason = msg,
                    recoveryLabel = "Relink ISO",
                    recoveryAction = RecoveryAction.RELINK_ISO
                )
                return@launch
            }

            val adapter = EmulatorRegistry.getAdapter(state.settings.activeEmulatorId)
            when (val result = adapter.launchIso(context, game.isoUri)) {
                is LaunchResult.Launched -> {
                    container.gameRepository.update(
                        game.copy(
                            accessStatus = IsoAccessStatus.READY.name,
                            lastPlayedAt = System.currentTimeMillis(),
                            lastCheckedAt = System.currentTimeMillis()
                        )
                    )
                    container.emulatorRepository.recordLaunch(
                        gameProfileId = game.id,
                        emulatorId = adapter.emulatorId,
                        launchMode = result.mode.name,
                        success = true,
                        message = result.message
                    )
                }
                is LaunchResult.RequiresManualHandoff -> {
                    container.emulatorRepository.recordLaunch(
                        gameProfileId = game.id,
                        emulatorId = adapter.emulatorId,
                        launchMode = "MANUAL_HANDOFF",
                        success = false,
                        message = result.reason
                    )
                    _launchSheet.value = LaunchSheetState.ManualHandoff(
                        title = "Manual Launch Handoff",
                        reason = result.reason,
                        steps = result.steps,
                        emulatorId = adapter.emulatorId
                    )
                }
                is LaunchResult.Failed -> {
                    container.emulatorRepository.recordLaunch(
                        gameProfileId = game.id,
                        emulatorId = adapter.emulatorId,
                        launchMode = adapter.launchMode.name,
                        success = false,
                        message = result.reason
                    )
                    _launchSheet.value = LaunchSheetState.Error(
                        title = "Unable to Launch Game",
                        reason = result.reason,
                        recoveryLabel = "Open Emulator Center",
                        recoveryAction = RecoveryAction.OPEN_EMULATOR_CENTER
                    )
                }
            }
        }
    }

    fun openEmulatorDirectly(emulatorId: String) {
        val adapter = EmulatorRegistry.getAdapter(emulatorId)
        val result = adapter.openEmulatorApp(context)
        if (result is LaunchResult.Failed) {
            _statusBanner.value = result.reason
        } else {
            _launchSheet.value = null
        }
    }

    companion object {
        fun factory(context: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(context.applicationContext, container) as T
                }
            }
    }
}
