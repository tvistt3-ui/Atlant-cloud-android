package com.example.cloudf.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudf.*
import com.example.cloudf.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileListScreen(viewModel: FileViewModel, onOpenMenu: () -> Unit) {
    val displayItems by viewModel.displayItems
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    val transferProgress by TransferProgress.currentProgress
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { viewModel.uploadFile(uri, context.contentResolver, context) } }

    var showAddMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var newItemName by remember { mutableStateOf("") }
    var itemToDelete by remember { mutableStateOf<Any?>(null) }

    val currentPath = viewModel.currentPath.value
    val isAtRoot = currentPath == "/" || currentPath == ""
    val isRootMode = viewModel.isRootMode.value

    Scaffold(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite),
                title = { 
                    val titlePrefix = if (isRootMode) stringResource(R.string.nav_system) else stringResource(R.string.nav_storage)
                    Text("$titlePrefix: $currentPath", fontSize = 14.sp, color = if (isDark) StealthWhite else StealthBlack) 
                },
                navigationIcon = { 
                    IconButton(onClick = { if(!isAtRoot) viewModel.navigateBack(context) else onOpenMenu() }) { 
                        Icon(if(!isAtRoot) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Menu, null, tint = if (isDark) StealthWhite else StealthBlack) 
                    } 
                },
                actions = { IconButton(onClick = { viewModel.fetchFileList(context) }) { Icon(Icons.Filled.Refresh, null, tint = if (isDark) StealthWhite else StealthBlack) } }
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (transferProgress != null) {
                    CircularProgressIndicator(progress = { transferProgress ?: 0f }, color = if (isDark) StealthWhite else StealthBlack, modifier = Modifier.padding(bottom = 8.dp))
                }
                Box {
                    FloatingActionButton(onClick = { showAddMenu = true }, containerColor = if (isDark) StealthGrey else Color.LightGray, contentColor = if (isDark) StealthWhite else StealthBlack, shape = androidx.compose.foundation.shape.CircleShape) { Icon(Icons.Filled.Add, null) }
                    DropdownMenu(expanded = showAddMenu, onDismissRequest = { showAddMenu = false }, modifier = Modifier.background(if (isDark) StealthSurface else StealthWhite)) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_create_folder), color = if(isDark) StealthWhite else StealthBlack) }, onClick = { showAddMenu = false; showCreateFolderDialog = true }, leadingIcon = { Icon(Icons.Default.CreateNewFolder, null, tint = if(isDark) StealthWhite else StealthBlack) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_create_file), color = if(isDark) StealthWhite else StealthBlack) }, onClick = { showAddMenu = false; showCreateFileDialog = true }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, null, tint = if(isDark) StealthWhite else StealthBlack) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_upload_file), color = if(isDark) StealthWhite else StealthBlack) }, onClick = { showAddMenu = false; launcher.launch("*/*") }, leadingIcon = { Icon(Icons.Default.UploadFile, null, tint = if(isDark) StealthWhite else StealthBlack) })
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!isAtRoot) {
                item(key = "back_button") {
                    BackFolderItem(isDark) { viewModel.navigateBack(context) }
                }
            }

            items(
                items = displayItems,
                key = { item -> 
                    when(item) {
                        is CloudItem.Folder -> "dir_${item.fullPath}"
                        is CloudItem.File -> "file_${item.record.filename}"
                    }
                },
                contentType = { item -> if (item is CloudItem.Folder) 0 else 1 }
            ) { item ->
                when (item) {
                    is CloudItem.Folder -> FolderItem(item.name, isDark, onClick = { viewModel.navigateTo(item, context) }, onDelete = { itemToDelete = item })
                    is CloudItem.File -> FileListItem(item.record, viewModel, onDelete = { itemToDelete = item.record })
                }
            }
        }
        
        if (viewModel.isLoading.value) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = if (isDark) StealthWhite else StealthBlack)
            }
        }
    }

    if (showCreateFolderDialog) {
        AlertDialog(onDismissRequest = { showCreateFolderDialog = false; newItemName = "" }, containerColor = if (isDark) StealthSurface else StealthWhite, title = { Text(stringResource(R.string.dialog_new_folder), color = if (isDark) StealthWhite else StealthBlack) }, text = { OutlinedTextField(value = newItemName, onValueChange = { newItemName = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth()) }, confirmButton = { TextButton(onClick = { if(newItemName.isNotBlank()){ viewModel.createFolderOnServer(newItemName, context); showCreateFolderDialog = false; newItemName = "" } }) { Text(stringResource(R.string.btn_create)) } })
    }
    if (showCreateFileDialog) {
        AlertDialog(onDismissRequest = { showCreateFileDialog = false; newItemName = "" }, containerColor = if (isDark) StealthSurface else StealthWhite, title = { Text(stringResource(R.string.dialog_new_file), color = if (isDark) StealthWhite else StealthBlack) }, text = { OutlinedTextField(value = newItemName, onValueChange = { newItemName = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth()) }, confirmButton = { TextButton(onClick = { if(newItemName.isNotBlank()){ viewModel.prepareNewFile(newItemName); showCreateFileDialog = false; newItemName = "" } }) { Text(stringResource(R.string.btn_create)) } })
    }
    if (itemToDelete != null) {
        val name = when(val f = itemToDelete) { is FileRecord -> f.name ?: f.filename?.split("/")?.last() ?: "Unknown"; is CloudItem.Folder -> f.name; else -> "" }
        AlertDialog(onDismissRequest = { itemToDelete = null }, containerColor = if (isDark) StealthSurface else StealthWhite, title = { Text(stringResource(R.string.dialog_delete_title), color = if (isDark) StealthWhite else StealthBlack) }, text = { Text(stringResource(R.string.dialog_delete_confirm, name), color = if (isDark) StealthWhite else StealthBlack) }, confirmButton = { TextButton(onClick = { viewModel.deleteFile(itemToDelete!!, context); itemToDelete = null }) { Text(stringResource(R.string.btn_delete), color = StealthRed) } }, dismissButton = { TextButton(onClick = { itemToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = StealthMuted) } })
    }
}
