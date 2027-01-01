package com.example

import android.content.Context
import com.example.data.backup.BackupManager
import com.example.data.db.AppDatabase
import com.example.data.prefs.SettingsStore
import com.example.data.repository.FaturaRepository
import com.example.export.TableExportManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val repository: FaturaRepository by lazy { FaturaRepository(appContext, database, settingsStore) }
    val backupManager: BackupManager by lazy { BackupManager(appContext, repository) }
    val exportManager: TableExportManager by lazy { TableExportManager(appContext) }
}
