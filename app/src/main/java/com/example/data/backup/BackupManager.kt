package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.model.TableBackupPayload
import com.example.data.repository.FaturaRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupManager(
    private val context: Context,
    private val repository: FaturaRepository
) {
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(TableBackupPayload::class.java).indent("  ")

    suspend fun exportToUri(destinationUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = TableBackupPayload(
                version = 2,
                exportedAt = System.currentTimeMillis(),
                prefs = repository.getPrefs(),
                tables = repository.getAllTablesSnapshot()
            )
            val json = adapter.toJson(payload)
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Cannot open destination stream")
        }
    }

    suspend fun importFromUri(sourceUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Cannot read backup file")
            val payload = adapter.fromJson(raw) ?: error("Invalid backup file")
            repository.restoreAll(payload.prefs, payload.tables)
            payload.tables.size
        }
    }
}
