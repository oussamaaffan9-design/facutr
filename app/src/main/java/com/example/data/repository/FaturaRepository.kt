package com.example.data.repository

import android.content.Context
import com.example.data.db.AppDatabase
import com.example.data.db.CustomTableEntity
import com.example.data.model.AppPrefs
import com.example.data.model.CustomTable
import com.example.data.model.TablePresetKind
import com.example.data.model.TablePresets
import com.example.data.prefs.SettingsStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class FaturaRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val settingsStore: SettingsStore
) {
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val tableAdapter = moshi.adapter(CustomTable::class.java)

    val prefsFlow: Flow<AppPrefs> = settingsStore.prefsFlow

    val tablesFlow: Flow<List<CustomTable>> = database.customTableDao().observeAll().map { list ->
        list.mapNotNull { entity ->
            runCatching { tableAdapter.fromJson(entity.payloadJson) }.getOrNull()
        }
    }

    suspend fun getPrefs(): AppPrefs = settingsStore.getPrefs()

    suspend fun savePrefs(prefs: AppPrefs) = settingsStore.savePrefs(prefs)

    suspend fun createTableFromPreset(preset: TablePresetKind, customTitle: String? = null): CustomTable {
        val prefs = settingsStore.getPrefs()
        val base = TablePresets.create(preset, prefs.defaultCurrency, prefs.uiLanguage)
        val table = base.copy(
            title = if (!customTitle.isNullOrBlank()) customTitle.trim() else base.title,
            primaryColorHex = prefs.defaultPrimaryColorHex
        )
        saveTable(table)
        return table
    }

    suspend fun getTableById(id: String): CustomTable? {
        val entity = database.customTableDao().getById(id) ?: return null
        return runCatching { tableAdapter.fromJson(entity.payloadJson) }.getOrNull()
    }

    suspend fun saveTable(table: CustomTable) {
        val updated = table.copy(updatedAt = System.currentTimeMillis())
        database.customTableDao().upsert(
            CustomTableEntity(
                id = updated.id,
                title = updated.title,
                rowCount = updated.rows.size,
                colCount = updated.columns.size,
                updatedAt = updated.updatedAt,
                payloadJson = tableAdapter.toJson(updated)
            )
        )
    }

    suspend fun duplicateTable(source: CustomTable): CustomTable {
        val now = System.currentTimeMillis()
        val suffix = if (source.language == com.example.data.model.AppLanguage.AR) " (نسخة)" else " (Copie)"
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            title = source.title + suffix,
            rows = source.rows.map { it.copy(id = UUID.randomUUID().toString()) },
            createdAt = now,
            updatedAt = now
        )
        saveTable(copy)
        return copy
    }

    suspend fun deleteTable(id: String) = database.customTableDao().deleteById(id)

    suspend fun getAllTablesSnapshot(): List<CustomTable> =
        database.customTableDao().getAllSnapshot().mapNotNull {
            runCatching { tableAdapter.fromJson(it.payloadJson) }.getOrNull()
        }

    suspend fun restoreAll(prefs: AppPrefs, tables: List<CustomTable>) {
        settingsStore.savePrefs(prefs)
        database.customTableDao().upsertAll(
            tables.map { t ->
                CustomTableEntity(
                    id = t.id,
                    title = t.title,
                    rowCount = t.rows.size,
                    colCount = t.columns.size,
                    updatedAt = t.updatedAt,
                    payloadJson = tableAdapter.toJson(t)
                )
            }
        )
    }

    suspend fun clearAllLocalData() {
        database.customTableDao().deleteAll()
        settingsStore.clearAll()
        withContext(Dispatchers.IO) {
            File(context.cacheDir, "exports").deleteRecursively()
        }
    }
}
