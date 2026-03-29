package com.example.cloudf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudf.*
import com.example.cloudf.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerManagerScreen(viewModel: FileViewModel) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    Scaffold(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = { 
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite), 
                title = { Text(stringResource(R.string.nav_servers), color = if (isDark) StealthWhite else StealthBlack, fontWeight = FontWeight.Bold) }, 
                navigationIcon = { 
                    IconButton(onClick = { viewModel.setMode(AppMode.STORAGE) }) { 
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = if (isDark) StealthWhite else StealthBlack) 
                    } 
                }
            ) 
        },
        floatingActionButton = { FloatingActionButton(onClick = { viewModel.isSetupMode.value = true }, containerColor = if (isDark) StealthGrey else Color.LightGray, contentColor = if (isDark) StealthWhite else StealthBlack, shape = CircleShape) { Icon(Icons.Filled.Add, null) } }
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            items(viewModel.serverList) { server ->
                val isLimited = server.apiToken.isBlank() && !server.memoryKey.isNullOrBlank()
                ListItem(
                    headlineContent = { Text(server.name, color = if (isDark) StealthWhite else StealthBlack) },
                    supportingContent = { Text(server.ip + if(isLimited) " (Limited)" else "", color = StealthMuted) },
                    leadingContent = { Icon(Icons.Filled.Dns, null, tint = if (isDark) StealthWhite else StealthBlack) },
                    trailingContent = { IconButton(onClick = { viewModel.currentControlServer.value = server }) { Icon(Icons.Filled.Settings, null, tint = if (isDark) StealthWhite else StealthBlack) } },
                    colors = ListItemDefaults.colors(containerColor = if (isDark) StealthBlack else StealthWhite),
                    modifier = Modifier.clickable { viewModel.selectServer(server, context) }
                )
                HorizontalDivider(color = StealthBorder)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralSettingsScreen(viewModel: FileViewModel) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    val lang = viewModel.appLanguage.value

    Scaffold(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = { 
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite), 
                title = { Text(stringResource(R.string.nav_settings), color = if (isDark) StealthWhite else StealthBlack) }, 
                navigationIcon = { 
                    IconButton(onClick = { viewModel.setMode(AppMode.STORAGE) }) { 
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = if (isDark) StealthWhite else StealthBlack) 
                    } 
                }
            ) 
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text(if(lang=="ru") "Язык" else "Language", color = StealthMuted, fontSize = 12.sp)
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Button(onClick = { viewModel.setLanguage(context, "ru") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if(lang=="ru") StealthWhite else StealthGrey, contentColor = if(lang=="ru") StealthBlack else StealthWhite)) { Text("Русский") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { viewModel.setLanguage(context, "en") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if(lang=="en") StealthWhite else StealthGrey, contentColor = if(lang=="en") StealthBlack else StealthWhite)) { Text("English") }
            }
            HorizontalDivider(color = StealthBorder, modifier = Modifier.padding(vertical = 16.dp))
            ListItem(headlineContent = { Text(if(lang=="ru") "Показывать превью" else "Show Previews", color = if (isDark) StealthWhite else StealthBlack) }, trailingContent = { Switch(checked = viewModel.showThumbnails.value, onCheckedChange = { viewModel.toggleThumbnails(context) }) }, colors = ListItemDefaults.colors(containerColor = Color.Transparent))
            HorizontalDivider(color = StealthBorder, modifier = Modifier.padding(vertical = 8.dp))
            ListItem(headlineContent = { Text(if(lang=="ru") "Темная тема" else "Dark Theme", color = if (isDark) StealthWhite else StealthBlack) }, trailingContent = { Switch(checked = viewModel.isDarkTheme.value, onCheckedChange = { viewModel.toggleTheme(context) }) }, colors = ListItemDefaults.colors(containerColor = Color.Transparent))
        }
    }
}
