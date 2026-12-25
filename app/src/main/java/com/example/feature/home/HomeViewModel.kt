package com.example.feature.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.emulator.NativeCoreBridge
import com.example.core.emulator.NativeCoreStatus
import com.example.data.local.GameProfileEntity
import com.example.data.local.LaunchRecordEntity
import com.example.data.local.SaveBackupEntity
import com.example.data.model.AppearanceSettings
import com.example.data.model.IsoAccessStatus
import com.example.data.repository.AppContainer
import com.example.feature.gameplay.GameplayActivity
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
    val coreStatus: NativeCoreStatus = NativeCoreStatus.Missing("Checking native Play! core…"),
    val latestLaunch: LaunchRecordEntity? = null,
    val launchSheet: LaunchSheetState? = null,
    val statusBanner: String? = null
)

sealed interface LaunchSheetState {
    data class CoreInfo(
        val title: String,
        val reason: String,
        val canProceedToGameplay: Boolean,
        val isoUri: String? = null,
        val isoName: String? = null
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
    OPEN_CORE_INFO,
    RELINK_ISO
}

class HomeViewModel(
    private val context: Context,
    private val container: AppContainer
) : ViewModel() {

    private val _launchSheet = MutableStateFlow<LaunchSheetState?>(null)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _coreTick = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = combine(
        container.preferences.settingsFlow,
        container.gameRepository.allProfiles,
        container.saveRepository.allBackups,
        container.emulatorRepository.latestLaunch,
        combine(_launchSheet, _statusBanner, _coreTick) { sheet, banner, tick ->
            Triple(sheet, banner, tick)
        }
    ) { settings, games, saves, latestLaunch, (sheet, banner, _) ->
        val activeGame = games.firstOrNull { it.id == settings.activeGameId } ?: games.firstOrNull()
        val coreStatus = NativeCoreBridge.inspectBundleStatus(context)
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
            coreStatus = coreStatus,
            latestLaunch = latestLaunch,
            launchSheet = sheet,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun refreshCoreStatus() {
        _coreTick.value += 1
    }

    fun dismissLaunchSheet() {
        _launchSheet.value = null
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showCoreStatusDialog() {
        val core = NativeCoreBridge.inspectBundleStatus(context)
        when (core) {
            is NativeCoreStatus.Bundled -> {
                _launchSheet.value = LaunchSheetState.CoreInfo(
                    title = "Play! Core Bundled",
                    reason = "Native libraries (libdownhill_host.so & libplay_libretro.so) are installed. Core loading is deferred until you tap Play Game so the launcher stays fast and crash-free.",
                    canProceedToGameplay = uiState.value.activeGame != null,
                    isoUri = uiState.value.activeGame?.isoUri,
                    isoName = uiState.value.activeGame?.displayName
                )
            }
            is NativeCoreStatus.Ready -> {
                _launchSheet.value = LaunchSheetState.CoreInfo(
                    title = "Play! Core Ready",
                    reason = "Embedded ${core.coreName} is loaded inside Downhill Native Android. ISOs open zero-copy via /proc/self/fd/ without copying files.",
                    canProceedToGameplay = uiState.value.activeGame != null,
                    isoUri = uiState.value.activeGame?.isoUri,
                    isoName = uiState.value.activeGame?.displayName
                )
            }
            is NativeCoreStatus.Missing -> {
                _launchSheet.value = LaunchSheetState.CoreInfo(
                    title = "Standalone Play! Core",
                    reason = core.reason,
                    canProceedToGameplay = false
                )
            }
            is NativeCoreStatus.Error -> {
                _launchSheet.value = LaunchSheetState.Error(
                    title = "Core Error",
                    reason = core.message,
                    recoveryLabel = "Close",
                    recoveryAction = RecoveryAction.OPEN_CORE_INFO
                )
            }
            else -> Unit
        }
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

    fun importBiosUri(uri: Uri) {
        viewModelScope.launch {
            val persisted = container.documentManager.takePersistableReadPermission(uri)
            val details = container.documentManager.inspectDocument(uri.toString())
            container.preferences.setBiosDocument(details.uri, details.fileName)
            _statusBanner.value = buildString {
                append("BIOS linked: ${details.fileName}")
                if (!persisted) append(" • Temporary permission")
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
                    emulatorId = "standalone_play_core",
                    launchMode = "STANDALONE_PRECHECK",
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

            container.gameRepository.update(
                game.copy(
                    accessStatus = IsoAccessStatus.READY.name,
                    lastPlayedAt = System.currentTimeMillis(),
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
            container.emulatorRepository.recordLaunch(
                gameProfileId = game.id,
                emulatorId = "standalone_play_core",
                launchMode = "STANDALONE_EMBEDDED",
                success = true,
                message = "Opened ${game.displayName} in standalone GameplayActivity (zero-copy /proc/self/fd/)."
            )
            launchGameplayActivity(game.isoUri, game.displayName)
        }
    }

    fun launchGameplayActivity(isoUri: String, isoName: String) {
        val intent = GameplayActivity.createIntent(context, isoUri, isoName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        _launchSheet.value = null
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
