package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        GameProfileEntity::class,
        SaveBackupEntity::class,
        EmulatorProfileEntity::class,
        LaunchRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DDDatabase : RoomDatabase() {
    abstract fun gameProfileDao(): GameProfileDao
    abstract fun saveBackupDao(): SaveBackupDao
    abstract fun emulatorProfileDao(): EmulatorProfileDao
    abstract fun launchRecordDao(): LaunchRecordDao

    companion object {
        const val ID_NETHER_AETHER = "nethersx2_aethersx2"
        const val ID_MANUAL_HANDOFF = "generic_manual_handoff"

        val defaultEmulators = listOf(
            EmulatorProfileEntity(
                id = ID_NETHER_AETHER,
                displayName = "NetherSX2 / AetherSX2",
                packageName = "xyz.aethersx2.android",
                launchActivity = "xyz.aethersx2.android.EmulationActivity",
                launchMode = "DIRECT_INTENT",
                supportsUriBoot = true
            ),
            EmulatorProfileEntity(
                id = ID_MANUAL_HANDOFF,
                displayName = "Generic Manual Handoff",
                packageName = "",
                launchActivity = null,
                launchMode = "MANUAL_HANDOFF",
                supportsUriBoot = false
            )
        )

        @Volatile
        private var instance: DDDatabase? = null

        fun getInstance(context: Context): DDDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DDDatabase::class.java,
                    "dd_launcher.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                instance?.emulatorProfileDao()?.insertAllIgnore(defaultEmulators)
                            }
                        }
                    })
                    .build()
                    .also { created ->
                        instance = created
                        CoroutineScope(Dispatchers.IO).launch {
                            created.emulatorProfileDao().insertAllIgnore(defaultEmulators)
                        }
                    }
            }
        }
    }
}
