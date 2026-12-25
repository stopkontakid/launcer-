package com.example.data.repository

import com.example.data.local.EmulatorProfileDao
import com.example.data.local.EmulatorProfileEntity
import com.example.data.local.GameProfileDao
import com.example.data.local.GameProfileEntity
import com.example.data.local.LaunchRecordDao
import com.example.data.local.LaunchRecordEntity
import com.example.data.local.SaveBackupDao
import com.example.data.local.SaveBackupEntity
import kotlinx.coroutines.flow.Flow

class GameRepository(private val dao: GameProfileDao) {
    val allProfiles: Flow<List<GameProfileEntity>> = dao.observeAll()

    suspend fun getById(id: Long): GameProfileEntity? = dao.getById(id)

    suspend fun insert(profile: GameProfileEntity): Long = dao.insert(profile)

    suspend fun update(profile: GameProfileEntity) = dao.update(profile)

    suspend fun deleteById(id: Long) = dao.deleteById(id)
}

class SaveRepository(private val dao: SaveBackupDao) {
    val allBackups: Flow<List<SaveBackupEntity>> = dao.observeAll()

    suspend fun getById(id: Long): SaveBackupEntity? = dao.getById(id)

    suspend fun insert(backup: SaveBackupEntity): Long = dao.insert(backup)

    suspend fun update(backup: SaveBackupEntity) = dao.update(backup)

    suspend fun deleteById(id: Long) = dao.deleteById(id)
}

class EmulatorRepository(
    private val emulatorDao: EmulatorProfileDao,
    private val launchDao: LaunchRecordDao
) {
    val allEmulators: Flow<List<EmulatorProfileEntity>> = emulatorDao.observeAll()
    val recentLaunches: Flow<List<LaunchRecordEntity>> = launchDao.observeRecent()
    val latestLaunch: Flow<LaunchRecordEntity?> = launchDao.observeLatest()

    suspend fun recordLaunch(
        gameProfileId: Long?,
        emulatorId: String,
        launchMode: String,
        success: Boolean,
        message: String
    ) {
        val now = System.currentTimeMillis()
        launchDao.insert(
            LaunchRecordEntity(
                gameProfileId = gameProfileId,
                emulatorId = emulatorId,
                launchMode = launchMode,
                success = success,
                diagnosticMessage = message,
                launchedAt = now
            )
        )
        emulatorDao.updateLaunchStatus(emulatorId, message, now)
    }
}
