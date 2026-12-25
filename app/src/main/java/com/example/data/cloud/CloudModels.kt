package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudGameProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val detectedSerial: String? = null,
    val detectedRegion: String? = null,
    val checksumSha256: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSaveCatalogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val originalFileName: String = "",
    val category: String = "MEMORY_CARD",
    val emulatorId: String = "",
    val saveFormat: String = "PS2",
    val fileSizeBytes: Long = 0L,
    val checksumSha256: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = "DARK",
    val accentTheme: String = "FACTORY_LIME",
    val navigationStyle: String = "FLOATING_CAPSULE",
    val selectedGraphicsPreset: String = "BALANCED",
    val showArtwork: Boolean = true,
    val reducedTransparency: Boolean = false,
    val reducedMotion: Boolean = false,
    val backgroundDim: Double = 0.38,
    val glassTransparency: Double = 0.68,
    val blurIntensity: Double = 0.65,
    val animationSpeed: Double = 1.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
