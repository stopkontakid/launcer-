package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameProfileDao {
    @Query("SELECT * FROM game_profiles ORDER BY COALESCE(lastPlayedAt, createdAt) DESC")
    fun observeAll(): Flow<List<GameProfileEntity>>

    @Query("SELECT * FROM game_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): GameProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: GameProfileEntity): Long

    @Update
    suspend fun update(entity: GameProfileEntity)

    @Query("DELETE FROM game_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SaveBackupDao {
    @Query("SELECT * FROM save_backups ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SaveBackupEntity>>

    @Query("SELECT * FROM save_backups WHERE category = :category ORDER BY updatedAt DESC")
    fun observeByCategory(category: String): Flow<List<SaveBackupEntity>>

    @Query("SELECT * FROM save_backups WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SaveBackupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SaveBackupEntity): Long

    @Update
    suspend fun update(entity: SaveBackupEntity)

    @Query("DELETE FROM save_backups WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface EmulatorProfileDao {
    @Query("SELECT * FROM emulator_profiles ORDER BY displayName ASC")
    fun observeAll(): Flow<List<EmulatorProfileEntity>>

    @Query("SELECT * FROM emulator_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EmulatorProfileEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<EmulatorProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EmulatorProfileEntity)

    @Query("UPDATE emulator_profiles SET lastLaunchResult = :result, lastLaunchAt = :timestamp WHERE id = :id")
    suspend fun updateLaunchStatus(id: String, result: String, timestamp: Long)
}

@Dao
interface LaunchRecordDao {
    @Query("SELECT * FROM launch_history ORDER BY launchedAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<LaunchRecordEntity>>

    @Query("SELECT * FROM launch_history ORDER BY launchedAt DESC LIMIT 1")
    fun observeLatest(): Flow<LaunchRecordEntity?>

    @Insert
    suspend fun insert(entity: LaunchRecordEntity): Long
}
