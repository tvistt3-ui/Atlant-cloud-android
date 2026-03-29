package com.example.cloudf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cloudf.AppMode
import com.example.cloudf.FileViewModel
import kotlinx.coroutines.launch

@Composable
fun MainAppContent(viewModel: FileViewModel) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    
    val currentMode by viewModel.currentMode
    val isDark = viewModel.isDarkTheme.value
    val server = viewModel.currentServer.value
    val lang = viewModel.appLanguage.value
    val context = LocalContext.current
    
    val isLimitedAccess = server?.apiToken.isNullOrBlank() && !server?.memoryKey.isNullOrBlank()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(280.dp), // Сужаем меню
                drawerContainerColor = if (isDark) StealthSurface else StealthWhite,
                windowInsets = WindowInsets(0)
            ) {
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                    Text(
                        server?.name ?: "AtlantCloud", 
                        modifier = Modifier.padding(16.dp), 
                        style = MaterialTheme.typography.headlineSmall, 
                        color = if (isDark) StealthWhite else StealthBlack, 
                        fontWeight = FontWeight.Bold
                    )
                    
                    NavigationDrawerItem(
                        label = { Text(if(lang=="ru") "Хранилище" else "Storage") }, 
                        selected = currentMode == AppMode.STORAGE, 
                        onClick = { viewModel.setMode(AppMode.STORAGE, context); scope.launch { drawerState.close() } }, 
                        icon = { Icon(Icons.Filled.Cloud, null) }
                    )
                    
                    if (!isLimitedAccess) {
                        NavigationDrawerItem(
                            label = { Text(if(lang=="ru") "Система" else "System") }, 
                            selected = currentMode == AppMode.SYSTEM, 
                            onClick = { viewModel.setMode(AppMode.SYSTEM, context); scope.launch { drawerState.close() } }, 
                            icon = { Icon(Icons.Filled.Dns, null) }
                        )
                        NavigationDrawerItem(
                            label = { Text(if(lang=="ru") "Терминал" else "Terminal") }, 
                            selected = currentMode == AppMode.TERMINAL, 
                            onClick = { viewModel.setMode(AppMode.TERMINAL); scope.launch { drawerState.close() } }, 
                            icon = { Icon(Icons.Filled.Terminal, null) }
                        )
                    }

                    NavigationDrawerItem(
                        label = { Text(if(lang=="ru") "Загрузки" else "Downloads") }, 
                        selected = currentMode == AppMode.DOWNLOADS, 
                        onClick = { viewModel.setMode(AppMode.DOWNLOADS); scope.launch { drawerState.close() } }, 
                        icon = { Icon(Icons.Filled.DownloadDone, null) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = StealthBorder)
                    
                    NavigationDrawerItem(
                        label = { Text(if(lang=="ru") "Узлы" else "Servers") }, 
                        selected = currentMode == AppMode.SERVERS, 
                        onClick = { viewModel.setMode(AppMode.SERVERS); scope.launch { drawerState.close() } }, 
                        icon = { Icon(Icons.Filled.Storage, null) }
                    )
                    
                    NavigationDrawerItem(
                        label = { Text(if(lang=="ru") "Настройки" else "Settings") }, 
                        selected = currentMode == AppMode.SETTINGS, 
                        onClick = { viewModel.setMode(AppMode.SETTINGS); scope.launch { drawerState.close() } }, 
                        icon = { Icon(Icons.Filled.Settings, null) }
                    )
                }
            }
        }
    ) {
        when (currentMode) {
            AppMode.TERMINAL -> if (!isLimitedAccess) SshConsoleScreen(viewModel, onOpenMenu = { scope.launch { drawerState.open() } }) else FileListScreen(viewModel, onOpenMenu = { scope.launch { drawerState.open() } })
            AppMode.DOWNLOADS -> DownloadsHistoryScreen(viewModel)
            else -> FileListScreen(viewModel, onOpenMenu = { scope.launch { drawerState.open() } })
        }
    }
}
