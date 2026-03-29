package com.example.cloudf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
fun DownloadsHistoryScreen(viewModel: FileViewModel) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    var fileForPicker by remember { mutableStateOf<LocalFile?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var fileToDelete by remember { mutableStateOf<LocalFile?>(null) }

    Scaffold(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = { 
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite), 
                title = { Text(stringResource(R.string.nav_downloads), color = if (isDark) StealthWhite else StealthBlack, fontWeight = FontWeight.Bold) }, 
                navigationIcon = { 
                    IconButton(onClick = { viewModel.setMode(AppMode.STORAGE) }) { 
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = if (isDark) StealthWhite else StealthBlack) 
                    } 
                }
            ) 
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(viewModel.downloadedFiles) { file ->
                val isTextFile = file.name.substringAfterLast(".", "").lowercase() in TEXT_EXTENSIONS
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (isDark) StealthSurface else Color(0xFFF5F5F5))) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.InsertDriveFile, null, modifier = Modifier.size(32.dp), tint = StealthMuted)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, color = if (isDark) StealthWhite else StealthBlack, fontSize = 14.sp, maxLines = 1)
                            Text(file.mimeType, color = StealthMuted, fontSize = 11.sp)
                        }
                        
                        Row {
                            if (isTextFile) IconButton(onClick = { viewModel.openLocalFileInEditor(file, context) }) { Icon(Icons.Default.Edit, null, tint = if (isDark) StealthWhite else StealthBlack) }
                            
                            IconButton(onClick = { viewModel.uploadFile(file.uri, context.contentResolver, context, "storage") }) { 
                                Icon(Icons.Default.CloudUpload, null, tint = if (isDark) StealthWhite else StealthBlack) 
                            }
                            
                            IconButton(onClick = { fileForPicker = file; showPicker = true }) { 
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, null, tint = if (isDark) StealthWhite else StealthBlack) 
                            }

                            IconButton(onClick = { viewModel.openDownloadedFile(context, file) }) { Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = if (isDark) StealthWhite else StealthBlack) }
                            IconButton(onClick = { fileToDelete = file }) { Icon(Icons.Filled.Delete, null, tint = StealthRed, modifier = Modifier.size(24.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showPicker && fileForPicker != null) {
        RemoteFolderPickerDialog(
            viewModel = viewModel,
            onDismiss = { showPicker = false },
            onFolderSelected = { path: String ->
                viewModel.uploadFile(fileForPicker!!.uri, context.contentResolver, context, path)
                showPicker = false
            }
        )
    }
    
    if (fileToDelete != null) {
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            containerColor = if (isDark) StealthSurface else StealthWhite,
            title = { Text(stringResource(R.string.dialog_delete_title), color = if (isDark) StealthWhite else StealthBlack) },
            text = { Text(stringResource(R.string.dialog_delete_confirm, fileToDelete?.name ?: ""), color = if (isDark) StealthWhite else StealthBlack) },
            confirmButton = { TextButton(onClick = { viewModel.deleteLocalFile(fileToDelete!!, context); fileToDelete = null }) { Text(stringResource(R.string.btn_delete), color = StealthRed) } },
            dismissButton = { TextButton(onClick = { fileToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = StealthMuted) } }
        )
    }
}
