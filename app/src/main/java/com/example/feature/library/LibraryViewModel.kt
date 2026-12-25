package com.example.feature.library

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.GameProfileEntity
import com.example.data.model.IsoAccessStatus
import com.example.data.repository.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChecksumProgress(
    val gameId: Long,
    val progress: Float
)

data class LibraryUiState(
    val profiles: List<GameProfileEntity> = emptyList(),
    val activeGameId: Long? = null,
    val checksumProgress: ChecksumProgress? = null,
    val statusMessage: String? = null,
    val isBusy: Boolean = false
)

class LibraryViewModel(
    private val context: Context,
    private val container: AppContainer
) : ViewModel() {

    private val _checksumProgress = MutableStateFlow<ChecksumProgress?>(null)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _isBusy = MutableStateFlow(false)
    private var checksumJob: Job? = null

    val uiState: StateFlow<LibraryUiState> = combine(
        container.gameRepository.allProfiles,
        container.preferences.settingsFlow,
        _checksumProgress,
        _statusMessage,
        _isBusy
    ) { profiles, settings, checksum, msg, busy ->
        LibraryUiState(
            profiles = profiles,
            activeGameId = settings.activeGameId ?: profiles.firstOrNull()?.id,
            checksumProgress = checksum,
            statusMessage = msg,
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun selectActiveGame(gameId: Long) {
        viewModelScope.launch {
            container.preferences.setActiveGameId(gameId)
            _statusMessage.value = "Selected as active Home profile."
        }
    }

    fun importIso(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val persisted = container.documentManager.takePersistableReadPermission(uri)
                val details = container.documentManager.inspectDocument(uri.toString())
                val isoMeta = container.documentManager.inspectIsoMetadata(uri.toString())
                val baseName = if (details.fileName.contains("downhill", ignoreCase = true)) {
                    "Downhill Domination"
                } else {
                    details.fileName.substringBeforeLast('.').ifBlank { "PS2 Disc Profile" }
                }
                val newId = container.gameRepository.insert(
                    GameProfileEntity(
                        displayName = baseName,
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
                _statusMessage.value = buildString {
                    append("Linked ${details.fileName}")
                    if (isoMeta.serial != null) append(" • ${isoMeta.serial} (${isoMeta.region ?: "Unknown"})")
                    if (!persisted) append(" • Note: provider did not persist permission")
                }
            } catch (e: Exception) {
                _statusMessage.value = "Import failed: ${e.localizedMessage ?: "Unreadable file"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun replaceIso(profile: GameProfileEntity, newUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                container.documentManager.takePersistableReadPermission(newUri)
                val details = container.documentManager.inspectDocument(newUri.toString())
                val isoMeta = container.documentManager.inspectIsoMetadata(newUri.toString())
                container.gameRepository.update(
                    profile.copy(
                        isoUri = details.uri,
                        fileName = details.fileName,
                        fileSizeBytes = details.fileSizeBytes,
                        storageLocation = details.storageLocation,
                        detectedSerial = isoMeta.serial,
                        detectedRegion = isoMeta.region,
                        checksumSha256 = null,
                        accessStatus = details.accessStatus.name,
                        lastCheckedAt = System.currentTimeMillis()
                    )
                )
                _statusMessage.value = "Replaced disc link with ${details.fileName}."
            } catch (e: Exception) {
                _statusMessage.value = "Replace failed: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun renameProfile(profile: GameProfileEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            container.gameRepository.update(profile.copy(displayName = clean))
            _statusMessage.value = "Renamed profile to $clean."
        }
    }

    fun updateArtwork(profile: GameProfileEntity, uri: Uri, isCover: Boolean) {
        viewModelScope.launch {
            try {
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                } ?: error("Could not decode selected image.")
                val savedUri = container.documentManager.copyArtworkBitmapToInternal(
                    bitmap = bitmap,
                    prefix = if (isCover) "cover_${profile.id}" else "hero_${profile.id}"
                )
                val updated = if (isCover) {
                    profile.copy(coverArtUri = savedUri)
                } else {
                    profile.copy(backgroundArtUri = savedUri)
                }
                container.gameRepository.update(updated)
                _statusMessage.value = if (isCover) "Updated cover artwork." else "Updated hero background."
            } catch (e: Exception) {
                _statusMessage.value = "Artwork update failed: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun verifyReadability(profile: GameProfileEntity) {
        viewModelScope.launch {
            val details = container.documentManager.inspectDocument(profile.isoUri)
            val isoMeta = if (details.accessStatus == IsoAccessStatus.READY) {
                container.documentManager.inspectIsoMetadata(profile.isoUri)
            } else null
            container.gameRepository.update(
                profile.copy(
                    fileName = if (details.fileName.isNotBlank()) details.fileName else profile.fileName,
                    fileSizeBytes = if (details.fileSizeBytes > 0L) details.fileSizeBytes else profile.fileSizeBytes,
                    detectedSerial = isoMeta?.serial ?: profile.detectedSerial,
                    detectedRegion = isoMeta?.region ?: profile.detectedRegion,
                    accessStatus = details.accessStatus.name,
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
            _statusMessage.value = "Verification result: ${details.accessStatus.label}"
        }
    }

    fun calculateChecksum(profile: GameProfileEntity) {
        checksumJob?.cancel()
        checksumJob = viewModelScope.launch {
            _checksumProgress.value = ChecksumProgress(profile.id, 0f)
            try {
                val hash = container.documentManager.computeSha256(
                    uriString = profile.isoUri,
                    expectedSizeBytes = profile.fileSizeBytes,
                    onProgress = { progress ->
                        _checksumProgress.value = ChecksumProgress(profile.id, progress)
                    }
                )
                container.gameRepository.update(
                    profile.copy(
                        checksumSha256 = hash,
                        accessStatus = IsoAccessStatus.READY.name,
                        lastCheckedAt = System.currentTimeMillis()
                    )
                )
                _statusMessage.value = "SHA-256 verified for ${profile.displayName}."
            } catch (_: CancellationException) {
                _statusMessage.value = "Checksum calculation cancelled."
            } catch (e: Exception) {
                _statusMessage.value = "Checksum failed: ${e.localizedMessage ?: "File unreadable"}"
            } finally {
                _checksumProgress.value = null
            }
        }
    }

    fun cancelChecksum() {
        checksumJob?.cancel()
        checksumJob = null
    }

    fun removeProfileOnly(profile: GameProfileEntity) {
        viewModelScope.launch {
            container.gameRepository.deleteById(profile.id)
            if (uiState.value.activeGameId == profile.id) {
                container.preferences.setActiveGameId(null)
            }
            _statusMessage.value = "Removed profile. Original ISO file was NOT deleted."
        }
    }

    companion object {
        fun factory(context: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LibraryViewModel(context.applicationContext, container) as T
                }
            }
    }
}
