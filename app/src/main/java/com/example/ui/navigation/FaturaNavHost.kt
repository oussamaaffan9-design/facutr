package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TableEditorScreen
import com.example.ui.screens.TablePreviewScreen
import com.example.ui.theme.MoroccanNavy
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

object FaturaRoutes {
    const val DASHBOARD = "dashboard"
    const val EDITOR = "editor"
    const val PREVIEW = "preview"
    const val SETTINGS = "settings"
}

@Composable
fun FaturaNavHost(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: FaturaRoutes.DASHBOARD

    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val tables by viewModel.tables.collectAsStateWithLifecycle()
    val totalCount by viewModel.allTablesCount.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeTable by viewModel.activeTable.collectAsStateWithLifecycle()
    val saveLabel by viewModel.saveLabel.collectAsStateWithLifecycle()

    val uiLang = prefs.uiLanguage
    val s = AppStrings.ui(uiLang)
    val isRtl = uiLang == AppLanguage.AR
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showNewTableSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.toast.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == FaturaRoutes.DASHBOARD) {
                    ExtendedFloatingActionButton(
                        onClick = { showNewTableSheet = true },
                        containerColor = MoroccanNavy,
                        contentColor = Color.White,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(s.newTable) },
                        modifier = Modifier.testTag("fab_new_table")
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = FaturaRoutes.DASHBOARD
                ) {
                    composable(FaturaRoutes.DASHBOARD) {
                        DashboardScreen(
                            tables = tables,
                            totalCount = totalCount,
                            searchQuery = searchQuery,
                            uiLanguage = uiLang,
                            showNewTableSheet = showNewTableSheet,
                            onDismissNewTableSheet = { showNewTableSheet = false },
                            onRequestNewTable = { showNewTableSheet = true },
                            onToggleLanguage = viewModel::toggleLanguage,
                            onOpenSettings = { navController.navigate(FaturaRoutes.SETTINGS) },
                            onSearchChange = viewModel::setSearchQuery,
                            onCreateFromPreset = { preset, customName ->
                                scope.launch {
                                    viewModel.createTable(preset, customName)
                                    navController.navigate(FaturaRoutes.EDITOR)
                                }
                            },
                            onOpenTable = { tbl ->
                                scope.launch {
                                    viewModel.openTable(tbl.id)
                                    navController.navigate(FaturaRoutes.EDITOR)
                                }
                            },
                            onExportTable = { tbl ->
                                scope.launch {
                                    viewModel.openTable(tbl.id)
                                    navController.navigate(FaturaRoutes.PREVIEW)
                                }
                            },
                            onDuplicateTable = viewModel::duplicateTable,
                            onDeleteTable = { tbl -> viewModel.deleteTable(tbl.id) }
                        )
                    }

                    composable(FaturaRoutes.EDITOR) {
                        activeTable?.let { tbl ->
                            TableEditorScreen(
                                table = tbl,
                                uiLanguage = uiLang,
                                saveLabel = saveLabel,
                                onBack = { navController.popBackStack() },
                                onUpdate = viewModel::updateActiveTable,
                                onSaveNow = viewModel::saveActiveNow,
                                onOpenExport = { navController.navigate(FaturaRoutes.PREVIEW) }
                            )
                        }
                    }

                    composable(FaturaRoutes.PREVIEW) {
                        activeTable?.let { tbl ->
                            TablePreviewScreen(
                                table = tbl,
                                uiLanguage = uiLang,
                                exportManager = viewModel.exportManager,
                                onBack = { navController.popBackStack() },
                                onNotify = viewModel::notify
                            )
                        }
                    }

                    composable(FaturaRoutes.SETTINGS) {
                        SettingsScreen(
                            prefs = prefs,
                            onBack = { navController.popBackStack() },
                            onSavePrefs = viewModel::savePrefs,
                            onExportBackup = viewModel::exportBackup,
                            onImportBackup = viewModel::importBackup,
                            onClearAllData = viewModel::clearAllData
                        )
                    }
                }
            }
        }
    }
}
