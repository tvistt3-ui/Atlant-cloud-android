package com.example.cloudf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.cloudf.FileViewModel

@Composable
fun RemoteFolderPickerDialog(viewModel: FileViewModel, onDismiss: () -> Unit, onFolderSelected: (String) -> Unit) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    val lang = viewModel.appLanguage.value
    
    LaunchedEffect(Unit) { viewModel.fetchPickerFolders(context, "/") }

    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.fillMaxWidth().height(500.dp), colors = CardDefaults.cardColors(containerColor = if (isDark) StealthSurface else StealthWhite)) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Text(if(lang=="ru") "Выберите папку" else "Select Folder", style = MaterialTheme.typography.titleLarge, color = if (isDark) StealthWhite else StealthBlack)
                Text(viewModel.pickerPath.value, fontSize = 11.sp, color = StealthMuted, maxLines = 1)
                
                Spacer(Modifier.height(12.dp))
                
                Box(modifier = Modifier.weight(1f)) {
                    if (viewModel.pickerLoading.value) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            if (viewModel.pickerPath.value != "/") {
                                item {
                                    ListItem(
                                        headlineContent = { Text("..", color = if (isDark) StealthWhite else StealthBlack) },
                                        leadingContent = { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = StealthMuted) },
                                        modifier = Modifier.clickable { 
                                            val parent = java.io.File(viewModel.pickerPath.value).parent ?: "/"
                                            viewModel.fetchPickerFolders(context, parent)
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                    )
                                }
                            }
                            items(viewModel.pickerFolders) { folder ->
                                ListItem(
                                    headlineContent = { Text(folder.name, color = if (isDark) StealthWhite else StealthBlack) },
                                    leadingContent = { Icon(Icons.Filled.Folder, null, tint = StealthMuted) },
                                    modifier = Modifier.clickable { viewModel.fetchPickerFolders(context, folder.path) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                            }
                        }
                    }
                }
                
                Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(if(lang=="ru") "ОТМЕНА" else "CANCEL", color = StealthMuted) }
                    Button(onClick = { onFolderSelected(viewModel.pickerPath.value) }, colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { 
                        Text(if(lang=="ru") "ВЫБРАТЬ" else "SELECT") 
                    }
                }
            }
        }
    }
}
