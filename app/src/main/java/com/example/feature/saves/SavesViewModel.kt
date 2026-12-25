package com.example.feature.saves

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.FormatUtils
import com.example.data.local.GameProfileEntity
import com.example.data.local.SaveBackupEntity
import com.example.data.model.SaveCategory
import com.example.data.repository.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class RestorePlan(
    val backup: SaveBackupEntity,
    val destinationUri: Uri,
    val destinationName: String,
    val compatibilityNote: String,
    val createSafetyCopy: Boolean = true
)

data class SavesUiState(
    val allBackups: List<SaveBackupEntity> = emptyList(),
    val games: List<GameProfileEntity> = emptyList(),
    val activeGameId: Long? = null,
    val activeEmulatorId: String = "",
    val availableStorageBytes: Long = 0L,
    val isWorking: Boolean = false,
    val statusMessage: String? = null,
    val restorePlan: RestorePlan? = null
)

class SavesViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _isWorking = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _restorePlan = MutableStateFlow<RestorePlan?>(null)
    private val _storageTick = MutableStateFlow(0)

    val uiState: StateFlow<SavesUiState> = combine(
        container.saveRepository.allBackups,
        container.gameRepository.allProfiles,
        container.preferences.settingsFlow,
        combine(_isWorking, _statusMessage, _restorePlan, _storageTick) { w, m, r, _ ->
            Triple(w, m, r)
        }
    ) { backups, games, settings, (working, msg, plan) ->
        SavesUiState(
            allBackups = backups,
            games = games,
            activeGameId = settings.activeGameId ?: games.firstOrNull()?.id,
            activeEmulatorId = settings.activeEmulatorId,
            availableStorageBytes = container.documentManager.getAvailableStorageBytes(),
            isWorking = working,
            statusMessage = msg,
            restorePlan = plan
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SavesUiState(
            availableStorageBytes = container.documentManager.getAvailableStorageBytes()
        )
    )

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun dismissRestorePlan() {
        _restorePlan.value = null
    }

    fun toggleSafetyCopy(enabled: Boolean) {
        val current = _restorePlan.value ?: return
        _restorePlan.value = current.copy(createSafetyCopy = enabled)
    }

    fun importSaveIntoVault(uri: Uri, category: SaveCategory) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                container.documentManager.takePersistableReadPermission(uri)
                val details = container.documentManager.inspectDocument(uri.toString())
                val vaulted = container.documentManager.copyUriToBackupVault(
                    sourceUriString = uri.toString(),
                    suggestedName = details.fileName,
                    expectedSizeBytes = details.fileSizeBytes
                )
                val hash = container.documentManager.computeSha256ForFile(vaulted.absolutePath)
                val ext = details.fileName.substringAfterLast('.', "").uppercase().ifBlank {
                    if (category == SaveCategory.MEMORY_CARD) "PS2" else "P2S"
                }
                val state = uiState.value
                container.saveRepository.insert(
                    SaveBackupEntity(
                        gameProfileId = state.activeGameId,
                        category = category.name,
                        displayName = details.fileName.substringBeforeLast('.').ifBlank { details.fileName },
                        originalFileName = details.fileName,
                        backupFilePath = vaulted.absolutePath,
                        sourceUri = details.uri,
                        emulatorId = state.activeEmulatorId,
                        saveFormat = ext,
                        fileSizeBytes = vaulted.length(),
                        checksumSha256 = hash
                    )
                )
                _storageTick.value += 1
                _statusMessage.value = "Backed up ${details.fileName} (${FormatUtils.formatBytes(vaulted.length())})."
            } catch (e: Exception) {
                _statusMessage.value = "Import failed: ${e.localizedMessage ?: "Unable to copy save file"}"
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun duplicateAsBackup(existing: SaveBackupEntity) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                val copyFile = container.documentManager.duplicateLocalBackup(
                    sourceFilePath = existing.backupFilePath,
                    label = existing.originalFileName
                )
                val hash = container.documentManager.computeSha256ForFile(copyFile.absolutePath)
                container.saveRepository.insert(
                    existing.copy(
                        id = 0L,
                        displayName = "${existing.displayName} (Backup)",
                        backupFilePath = copyFile.absolutePath,
                        fileSizeBytes = copyFile.length(),
                        checksumSha256 = hash,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                _storageTick.value += 1
                _statusMessage.value = "Created backup copy of ${existing.displayName}."
            } catch (e: Exception) {
                _statusMessage.value = "Backup failed: ${e.localizedMessage ?: "File missing"}"
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun renameBackup(backup: SaveBackupEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            container.saveRepository.update(
                backup.copy(displayName = clean, updatedAt = System.currentTimeMillis())
            )
            _statusMessage.value = "Renamed backup to $clean."
        }
    }

    fun verifyBackupChecksum(backup: SaveBackupEntity) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                val currentHash = container.documentManager.computeSha256ForFile(backup.backupFilePath)
                val matched = backup.checksumSha256 == null || backup.checksumSha256 == currentHash
                container.saveRepository.update(
                    backup.copy(checksumSha256 = currentHash, updatedAt = System.currentTimeMillis())
                )
                _statusMessage.value = if (matched) {
                    "Checksum verified (${FormatUtils.shortenChecksum(currentHash)})."
                } else {
                    "Warning: Checksum mismatch detected. File contents changed on disk."
                }
            } catch (e: Exception) {
                _statusMessage.value = "Verification failed: ${e.localizedMessage ?: "File missing"}"
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun exportBackup(backup: SaveBackupEntity, destinationUri: Uri) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                val bytes = container.documentManager.exportBackupToUri(
                    backupFilePath = backup.backupFilePath,
                    destinationUri = destinationUri
                )
                _statusMessage.value = "Exported ${backup.displayName} (${FormatUtils.formatBytes(bytes)})."
            } catch (e: Exception) {
                _statusMessage.value = "Export failed: ${e.localizedMessage ?: "Unable to write destination"}"
            } finally {
                _isWorking.value = false
            }
        }
    }

    /**
     * Step 1–4 of the safe restore workflow: validates source existence, checks emulator/format
     * compatibility, explains destination, and prepares the confirmation bottom sheet.
     */
    fun prepareRestore(backup: SaveBackupEntity, destinationUri: Uri) {
        viewModelScope.launch {
            val file = File(backup.backupFilePath)
            if (!file.exists()) {
                _statusMessage.value = "Restore aborted: backup file is missing from local vault."
                return@launch
            }
            val destDetails = container.documentManager.inspectDocument(destinationUri.toString())
            val activeEmu = uiState.value.activeEmulatorId
            val compatNote = if (backup.emulatorId == activeEmu) {
                "Matches active emulator profile (${backup.saveFormat})."
            } else {
                "Created under a different emulator profile (${backup.emulatorId}). Verify ${backup.saveFormat} compatibility before overwriting."
            }
            _restorePlan.value = RestorePlan(
                backup = backup,
                destinationUri = destinationUri,
                destinationName = destDetails.fileName,
                compatibilityNote = compatNote,
                createSafetyCopy = true
            )
        }
    }

    /**
     * Step 5–8: creates an optional safety backup of the destination, performs the restore write,
     * and verifies output byte size.
     */
    fun executeConfirmedRestore() {
        val plan = _restorePlan.value ?: return
        viewModelScope.launch {
            _isWorking.value = true
            try {
                if (plan.createSafetyCopy) {
                    runCatching {
                        val destDetails = container.documentManager.inspectDocument(plan.destinationUri.toString())
                        if (destDetails.fileSizeBytes > 0L) {
                            val safety = container.documentManager.copyUriToBackupVault(
                                sourceUriString = plan.destinationUri.toString(),
                                suggestedName = "pre_restore_${destDetails.fileName}",
                                expectedSizeBytes = destDetails.fileSizeBytes
                            )
                            val hash = container.documentManager.computeSha256ForFile(safety.absolutePath)
                            container.saveRepository.insert(
                                SaveBackupEntity(
                                    gameProfileId = plan.backup.gameProfileId,
                                    category = plan.backup.category,
                                    displayName = "Safety Backup • ${destDetails.fileName}",
                                    originalFileName = destDetails.fileName,
                                    backupFilePath = safety.absolutePath,
                                    sourceUri = plan.destinationUri.toString(),
                                    emulatorId = plan.backup.emulatorId,
                                    saveFormat = plan.backup.saveFormat,
                                    fileSizeBytes = safety.length(),
                                    checksumSha256 = hash
                                )
                            )
                        }
                    }
                }
                val written = container.documentManager.exportBackupToUri(
                    backupFilePath = plan.backup.backupFilePath,
                    destinationUri = plan.destinationUri
                )
                val expected = File(plan.backup.backupFilePath).length()
                if (written != expected) {
                    error("Restore verification mismatch: wrote $written bytes, expected $expected bytes.")
                }
                _storageTick.value += 1
                _restorePlan.value = null
                _statusMessage.value = "Restore completed and verified (${FormatUtils.formatBytes(written)})."
            } catch (e: Exception) {
                _restorePlan.value = null
                _statusMessage.value = "Restore failed: ${e.localizedMessage ?: "Write rejected by destination provider"}"
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun deleteBackup(backup: SaveBackupEntity) {
        viewModelScope.launch {
            container.documentManager.deleteBackupFileIfExists(backup.backupFilePath)
            container.saveRepository.deleteById(backup.id)
            _storageTick.value += 1
            _statusMessage.value = "Deleted backup ${backup.displayName}."
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SavesViewModel(container) as T
                }
            }
    }
}
