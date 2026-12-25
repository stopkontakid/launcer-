package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.core.common.OperationType
import com.example.core.common.handleFirestoreError
import com.example.data.local.GameProfileEntity
import com.example.data.local.SaveBackupEntity
import com.example.data.model.AppearanceSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google before accessing Cloud Sync.")
    }

    fun observeGameProfiles(uid: String): Flow<List<CloudGameProfile>> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "users/$uid/gameProfiles"
        emitAll(
            db.collection("users").document(uid).collection("gameProfiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudGameProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSaveCatalog(uid: String): Flow<List<CloudSaveCatalogEntry>> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "users/$uid/saveCatalog"
        emitAll(
            db.collection("users").document(uid).collection("saveCatalog")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSaveCatalogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(uid: String): Flow<CloudPreferences?> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "users/$uid/preferences/appearance"
        emitAll(
            db.collection("users").document(uid).collection("preferences").document("appearance")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CloudPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertGameProfile(local: GameProfileEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/gameProfiles"
        return try {
            val uid = requireUserId()
            val docId = "local_${local.id}"
            val docRef = db.collection("users").document(uid).collection("gameProfiles").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()

            val displayName = local.displayName.trim().ifBlank { "Downhill Domination" }.take(80)
            val fileName = local.fileName.trim().ifBlank { "disc.iso" }.take(180)
            val size = local.fileSizeBytes.coerceIn(0L, 20_000_000_000L)

            if (existing.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("displayName", displayName)
                    put("fileName", fileName)
                    put("fileSizeBytes", size)
                    local.detectedSerial?.take(32)?.let { put("detectedSerial", it) }
                    local.detectedRegion?.take(24)?.let { put("detectedRegion", it) }
                    local.checksumSha256?.take(64)?.let { put("checksumSha256", it) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    put("fileName", fileName)
                    put("fileSizeBytes", size)
                    local.detectedSerial?.take(32)?.let { put("detectedSerial", it) }
                    local.detectedRegion?.take(24)?.let { put("detectedRegion", it) }
                    local.checksumSha256?.take(64)?.let { put("checksumSha256", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudGameProfile(docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/gameProfiles/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("gameProfiles").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertSaveCatalogEntry(local: SaveBackupEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saveCatalog"
        return try {
            val uid = requireUserId()
            val docId = "backup_${local.id}"
            val docRef = db.collection("users").document(uid).collection("saveCatalog").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()

            val displayName = local.displayName.trim().ifBlank { "Save Backup" }.take(80)
            val originalName = local.originalFileName.trim().ifBlank { "save.ps2" }.take(180)
            val category = if (local.category == "SAVE_STATE") "SAVE_STATE" else "MEMORY_CARD"
            val emulatorId = local.emulatorId.trim().ifBlank { "nethersx2_aethersx2" }.take(64)
            val saveFormat = local.saveFormat.trim().ifBlank { "PS2" }.take(20)
            val size = local.fileSizeBytes.coerceIn(0L, 1_000_000_000L)

            if (existing.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("displayName", displayName)
                    put("originalFileName", originalName)
                    put("category", category)
                    put("emulatorId", emulatorId)
                    put("saveFormat", saveFormat)
                    put("fileSizeBytes", size)
                    local.checksumSha256?.take(64)?.let { put("checksumSha256", it) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    put("originalFileName", originalName)
                    put("category", category)
                    put("emulatorId", emulatorId)
                    put("saveFormat", saveFormat)
                    put("fileSizeBytes", size)
                    local.checksumSha256?.take(64)?.let { put("checksumSha256", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudSaveEntry(docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saveCatalog/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("saveCatalog").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushPreferences(settings: AppearanceSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/appearance"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("preferences").document("appearance")
            docPath = docRef.path
            val existing = docRef.get().await()

            val mutableFields = mapOf(
                "themeMode" to settings.themeMode.name,
                "accentTheme" to settings.accentTheme.name,
                "navigationStyle" to settings.navigationStyle.name,
                "selectedGraphicsPreset" to settings.selectedGraphicsPreset.name,
                "showArtwork" to settings.showArtwork,
                "reducedTransparency" to settings.reducedTransparency,
                "reducedMotion" to settings.reducedMotion,
                "backgroundDim" to settings.backgroundDim.toDouble().coerceIn(0.0, 0.85),
                "glassTransparency" to settings.glassTransparency.toDouble().coerceIn(0.45, 0.96),
                "blurIntensity" to settings.blurIntensity.toDouble().coerceIn(0.0, 1.0),
                "animationSpeed" to settings.animationSpeed.toDouble().coerceIn(0.5, 2.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (existing.exists()) {
                docRef.update(mutableFields).await()
            } else {
                docRef.set(
                    mutableFields + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
