package com.example.feature.cloud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.cloud.CloudGameProfile
import com.example.data.cloud.CloudPreferences
import com.example.data.cloud.CloudSaveCatalogEntry
import com.example.data.cloud.CloudSyncRepository
import com.example.data.model.AccentTheme
import com.example.data.model.GraphicsPreset
import com.example.data.model.NavigationStyle
import com.example.data.model.ThemeMode
import com.example.data.repository.AppContainer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudListState<out T> {
    data object Loading : CloudListState<Nothing>
    data class Success<T>(val data: T) : CloudListState<T>
    data class Error(val message: String) : CloudListState<Nothing>
}

class CloudSyncViewModel(
    private val userId: String,
    private val container: AppContainer,
    private val cloudRepository: CloudSyncRepository
) : ViewModel() {

    val cloudProfiles: StateFlow<CloudListState<List<CloudGameProfile>>> =
        cloudRepository.observeGameProfiles(userId)
            .map<List<CloudGameProfile>, CloudListState<List<CloudGameProfile>>> {
                CloudListState.Success(it)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(CloudListState.Error((fsError ?: error).message ?: "Failed to load synced profiles."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudListState.Loading
            )

    val cloudSaves: StateFlow<CloudListState<List<CloudSaveCatalogEntry>>> =
        cloudRepository.observeSaveCatalog(userId)
            .map<List<CloudSaveCatalogEntry>, CloudListState<List<CloudSaveCatalogEntry>>> {
                CloudListState.Success(it)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(CloudListState.Error((fsError ?: error).message ?: "Failed to load synced save catalog."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudListState.Loading
            )

    val cloudPreferences: StateFlow<CloudListState<CloudPreferences?>> =
        cloudRepository.observePreferences(userId)
            .map<CloudPreferences?, CloudListState<CloudPreferences?>> {
                CloudListState.Success(it)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(CloudListState.Error((fsError ?: error).message ?: "Failed to load cloud preferences."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudListState.Loading
            )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun syncAllMetadataToCloud() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val localProfiles = container.gameRepository.allProfiles.first()
                val localSaves = container.saveRepository.allBackups.first()
                val localPrefs = container.preferences.settingsFlow.first()

                var failures = 0
                localProfiles.forEach { profile ->
                    if (cloudRepository.upsertGameProfile(profile).isFailure) failures++
                }
                localSaves.forEach { save ->
                    if (cloudRepository.upsertSaveCatalogEntry(save).isFailure) failures++
                }
                if (cloudRepository.pushPreferences(localPrefs).isFailure) failures++

                _statusMessage.value = if (failures == 0) {
                    "Synced ${localProfiles.size} profile(s), ${localSaves.size} backup index entry(s), and preferences."
                } else {
                    "Sync finished with $failures error(s). Check connectivity or permissions."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Cloud sync failed."
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun applyCloudPreferencesToDevice(cloud: CloudPreferences) {
        viewModelScope.launch {
            try {
                enumValues<ThemeMode>().firstOrNull { it.name == cloud.themeMode }?.let {
                    container.preferences.setThemeMode(it)
                }
                enumValues<AccentTheme>().firstOrNull { it.name == cloud.accentTheme }?.let {
                    container.preferences.setAccentTheme(it)
                }
                enumValues<NavigationStyle>().firstOrNull { it.name == cloud.navigationStyle }?.let {
                    container.preferences.setNavigationStyle(it)
                }
                enumValues<GraphicsPreset>().firstOrNull { it.name == cloud.selectedGraphicsPreset }?.let {
                    container.preferences.setGraphicsPreset(it)
                }
                container.preferences.setShowArtwork(cloud.showArtwork)
                container.preferences.setReducedTransparency(cloud.reducedTransparency)
                container.preferences.setReducedMotion(cloud.reducedMotion)
                container.preferences.setBackgroundDim(cloud.backgroundDim.toFloat())
                container.preferences.setGlassTransparency(cloud.glassTransparency.toFloat())
                container.preferences.setBlurIntensity(cloud.blurIntensity.toFloat())
                container.preferences.setAnimationSpeed(cloud.animationSpeed.toFloat())
                _statusMessage.value = "Applied cloud appearance preferences locally."
            } catch (e: Exception) {
                _statusMessage.value = "Failed to apply preferences: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun deleteCloudProfile(docId: String) {
        viewModelScope.launch {
            val result = cloudRepository.deleteCloudGameProfile(docId)
            _statusMessage.value = if (result.isSuccess) {
                "Removed profile metadata from Cloud Sync."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Delete failed."
            }
        }
    }

    fun deleteCloudSaveEntry(docId: String) {
        viewModelScope.launch {
            val result = cloudRepository.deleteCloudSaveEntry(docId)
            _statusMessage.value = if (result.isSuccess) {
                "Removed backup index entry from Cloud Sync."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Delete failed."
            }
        }
    }

    companion object {
        fun factory(
            userId: String,
            container: AppContainer,
            cloudRepository: CloudSyncRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CloudSyncViewModel(userId, container, cloudRepository)
            }
        }
    }
}
