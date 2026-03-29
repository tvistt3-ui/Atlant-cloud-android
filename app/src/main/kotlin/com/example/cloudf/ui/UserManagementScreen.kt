package com.example.cloudf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudf.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManagementScreen(viewModel: FileViewModel) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    val lang = viewModel.appLanguage.value
    var showAddDialog by remember { mutableStateOf(false) }
    var newUserName by remember { mutableStateOf("") }
    var newUserQuota by remember { mutableStateOf("10") }
    
    var userToDelete by remember { mutableStateOf<MemoryUser?>(null) }
    var status by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if(lang=="ru") "Управление пользователями" else "User Management", color = if(isDark) StealthWhite else StealthBlack, fontWeight = FontWeight.Bold)
            IconButton(onClick = { showAddDialog = true }) { Icon(Icons.Default.Add, null, tint = if(isDark) StealthWhite else StealthBlack) }
        }

        if (status.isNotEmpty()) {
            Text(status, color = Color.Green, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        }

        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(viewModel.memoryUsers) { user ->
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (isDark) StealthSurface else Color(0xFFF5F5F5))) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, null, tint = StealthMuted)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.name, color = if (isDark) StealthWhite else StealthBlack, fontWeight = FontWeight.Bold)
                            Text("Quota: ${user.quotaGb} GB", color = StealthMuted, fontSize = 12.sp)
                            
                            if (user.key != null) {
                                // Копирование ПОЛНОГО инвайт-ключа при клике
                                Row(
                                    modifier = Modifier.clickable { 
                                        val fullInvite = viewModel.generateFullInvite(user.key)
                                        copyToClipboard(context, "InviteCode", fullInvite)
                                    }, 
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if(lang=="ru") "Копировать инвайт" else "Copy Invite", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        IconButton(onClick = { userToDelete = user }) {
                            Icon(Icons.Default.Delete, null, tint = StealthRed)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = if (isDark) StealthSurface else StealthWhite,
            title = { Text(if(lang=="ru") "Новый пользователь" else "New User", color = if(isDark) StealthWhite else StealthBlack) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newUserName, onValueChange = { newUserName = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newUserQuota, onValueChange = { newUserQuota = it }, label = { Text("Quota (GB)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newUserName.isNotBlank()) {
                        viewModel.addMemoryUser(context, MemoryUser(newUserName, newUserQuota.toDoubleOrNull() ?: 10.0))
                        showAddDialog = false
                        newUserName = ""
                    }
                }) { Text("ADD") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("CANCEL") } }
        )
    }

    if (userToDelete != null) {
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            containerColor = if (isDark) StealthSurface else StealthWhite,
            title = { Text(if(lang=="ru") "Удаление пользователя" else "Delete User", color = if(isDark) StealthWhite else StealthBlack) },
            text = { Text(if(lang=="ru") "Удалить пользователя ${userToDelete?.name} через SSH?" else "Delete user ${userToDelete?.name} via SSH?", color = if(isDark) StealthWhite else StealthBlack) },
            confirmButton = {
                TextButton(onClick = {
                    val targetUser = userToDelete!!
                    viewModel.deleteUserViaSsh(context, targetUser) { status = it }
                    userToDelete = null
                }) { Text("DELETE", color = StealthRed) }
            },
            dismissButton = { TextButton(onClick = { userToDelete = null }) { Text("CANCEL") } }
        )
    }
}
