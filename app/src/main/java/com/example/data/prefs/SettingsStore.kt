package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppPrefs
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.faturaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fatura_notepad_prefs"
)

class SettingsStore(
    private val context: Context,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val prefsKey = stringPreferencesKey("app_prefs_json")
    private val adapter = moshi.adapter(AppPrefs::class.java)

    val prefsFlow: Flow<AppPrefs> = context.faturaDataStore.data.map { prefs ->
        val raw = prefs[prefsKey]
        if (raw.isNullOrBlank()) AppPrefs()
        else runCatching { adapter.fromJson(raw) }.getOrNull() ?: AppPrefs()
    }

    suspend fun getPrefs(): AppPrefs = prefsFlow.first()

    suspend fun savePrefs(prefs: AppPrefs) {
        val json = adapter.toJson(prefs)
        context.faturaDataStore.edit { store ->
            store[prefsKey] = json
        }
    }

    suspend fun clearAll() {
        context.faturaDataStore.edit { it.clear() }
    }
}
