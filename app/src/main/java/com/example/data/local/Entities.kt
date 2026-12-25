package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "game_profiles")
data class GameProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val displayName: String,
    val isoUri: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val storageLocation: String,
    val detectedSerial: String? = null,
    val detectedRegion: String? = null,
    val coverArtUri: String? = null,
    val backgroundArtUri: String? = null,
    val checksumSha256: String? = null,
    val accessStatus: String = "UNVERIFIED",
    val lastCheckedAt: Long? = null,
    val lastPlayedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "save_backups")
data class SaveBackupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameProfileId: Long? = null,
    val category: String, // MEMORY_CARD or SAVE_STATE
    val displayName: String,
    val originalFileName: String,
    val backupFilePath: String,
    val sourceUri: String? = null,
    val emulatorId: String,
    val saveFormat: String,
    val fileSizeBytes: Long,
    val checksumSha256: String? = null,
    val screenshotUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "emulator_profiles")
data class EmulatorProfileEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val packageName: String,
    val launchActivity: String?,
    val launchMode: String, // DIRECT_INTENT or MANUAL_HANDOFF
    val supportsUriBoot: Boolean,
    val lastLaunchResult: String? = null,
    val lastLaunchAt: Long? = null
)

@Entity(tableName = "launch_history")
data class LaunchRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameProfileId: Long?,
    val emulatorId: String,
    val launchMode: String,
    val success: Boolean,
    val diagnosticMessage: String,
    val launchedAt: Long = System.currentTimeMillis()
)
