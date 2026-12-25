package com.example.data.repository

import android.content.Context
import com.example.data.local.DDDatabase
import com.example.data.local.PreferencesDataStore
import com.example.integration.documents.DocumentManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = DDDatabase.getInstance(appContext)

    val preferences = PreferencesDataStore(appContext)
    val documentManager = DocumentManager(appContext)
    val gameRepository = GameRepository(database.gameProfileDao())
    val saveRepository = SaveRepository(database.saveBackupDao())
    val emulatorRepository = EmulatorRepository(
        emulatorDao = database.emulatorProfileDao(),
        launchDao = database.launchRecordDao()
    )
}
