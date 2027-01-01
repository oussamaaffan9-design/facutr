package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.AppLanguage
import com.example.data.model.AppPrefs
import com.example.data.model.CustomTable
import com.example.data.model.TablePresetKind
import com.example.ui.i18n.AppStrings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val container: AppContainer) : ViewModel() {

    val repository = container.repository
    val exportManager = container.exportManager
    private val backupManager = container.backupManager

    val prefs: StateFlow<AppPrefs> = repository.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPrefs())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val tables: StateFlow<List<CustomTable>> = combine(
        repository.tablesFlow,
        _searchQuery
    ) { all, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) all
        else all.filter { t ->
            t.title.lowercase().contains(q) ||
                t.subtitle.lowercase().contains(q) ||
                t.notes.lowercase().contains(q) ||
                t.columns.any { it.name.lowercase().contains(q) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTablesCount: StateFlow<Int> = repository.tablesFlow
        .combine(_searchQuery) { all, _ -> all.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _activeTable = MutableStateFlow<CustomTable?>(null)
    val activeTable: StateFlow<CustomTable?> = _activeTable.asStateFlow()

    private val _saveLabel = MutableStateFlow<String?>(null)
    val saveLabel: StateFlow<String?> = _saveLabel.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast = _toast.asSharedFlow()

    private var autoSaveJob: Job? = null

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val current = prefs.value
            val next = if (current.uiLanguage == AppLanguage.FR) AppLanguage.AR else AppLanguage.FR
            repository.savePrefs(current.copy(uiLanguage = next))
        }
    }

    fun savePrefs(newPrefs: AppPrefs) {
        viewModelScope.launch {
            repository.savePrefs(newPrefs)
            _toast.tryEmit(AppStrings.ui(newPrefs.uiLanguage).saved)
        }
    }

    suspend fun createTable(preset: TablePresetKind, customTitle: String? = null): CustomTable {
        val created = repository.createTableFromPreset(preset, customTitle)
        _activeTable.value = created
        return created
    }

    suspend fun openTable(id: String): CustomTable? {
        val found = repository.getTableById(id)
        _activeTable.value = found
        return found
    }

    fun updateActiveTable(transform: (CustomTable) -> CustomTable) {
        val current = _activeTable.value ?: return
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _activeTable.value = updated
        scheduleAutoSave(updated)
    }

    fun saveActiveNow() {
        val current = _activeTable.value ?: return
        autoSaveJob?.cancel()
        viewModelScope.launch {
            repository.saveTable(current)
            val s = AppStrings.ui(prefs.value.uiLanguage)
            _saveLabel.value = s.saved
            delay(1200)
            if (_saveLabel.value == s.saved) _saveLabel.value = null
        }
    }

    private fun scheduleAutoSave(table: CustomTable) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(350)
            repository.saveTable(table)
            val s = AppStrings.ui(prefs.value.uiLanguage)
            _saveLabel.value = s.saved
            delay(1200)
            if (_saveLabel.value == s.saved) _saveLabel.value = null
        }
    }

    fun duplicateTable(table: CustomTable) {
        viewModelScope.launch { repository.duplicateTable(table) }
    }

    fun deleteTable(id: String) {
        viewModelScope.launch {
            repository.deleteTable(id)
            if (_activeTable.value?.id == id) _activeTable.value = null
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val s = AppStrings.ui(prefs.value.uiLanguage)
            backupManager.exportToUri(uri)
                .onSuccess { _toast.tryEmit(s.backupExported) }
                .onFailure { _toast.tryEmit(s.backupFailed) }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val s = AppStrings.ui(prefs.value.uiLanguage)
            backupManager.importFromUri(uri)
                .onSuccess { _toast.tryEmit(s.backupRestored) }
                .onFailure { _toast.tryEmit(s.backupFailed) }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            val lang = prefs.value.uiLanguage
            repository.clearAllLocalData()
            _activeTable.value = null
            _toast.tryEmit(AppStrings.ui(lang).allCleared)
        }
    }

    fun notify(msg: String) {
        _toast.tryEmit(msg)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}
