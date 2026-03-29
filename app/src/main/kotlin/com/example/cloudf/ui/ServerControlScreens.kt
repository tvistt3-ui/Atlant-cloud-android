package com.example.cloudf.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloudf.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerControlScreen(server: ServerConfig, onBack: () -> Unit, viewModel: FileViewModel) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    val lang = viewModel.appLanguage.value
    var activeMenu by remember { mutableStateOf<String?>(null) }
    val isLimited = server.apiToken.isBlank() && !server.memoryKey.isNullOrBlank()

    Scaffold(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite), title = { Text(if(lang=="ru") "Настройки Узла" else "Node Settings", color = if (isDark) StealthWhite else StealthBlack) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = if (isDark) StealthWhite else StealthBlack) } }) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { activeMenu = "config" }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { Text(if(lang=="ru") "КОНФИГУРАЦИЯ" else "CONFIGURATION", color = StealthWhite) }
            
            if (!isLimited) {
                Button(onClick = { activeMenu = "users" }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { Text(if(lang=="ru") "ПОЛЬЗОВАТЕЛИ" else "USERS", color = StealthWhite) }
                Button(onClick = { activeMenu = "services" }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { Text(if(lang=="ru") "СЕРВИСЫ" else "SERVICES", color = StealthWhite) }
            }
            
            Spacer(Modifier.weight(1f))
            Button(onClick = { viewModel.deleteServerFromList(server, context); onBack() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthRed)) { Text(if(lang=="ru") "УДАЛИТЬ УЗЕЛ" else "DELETE NODE", color = StealthWhite) }
        }
    }

    if (activeMenu != null) {
        Dialog(onDismissRequest = { activeMenu = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(modifier = Modifier.fillMaxSize(), color = if (isDark) StealthBlack else StealthWhite) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { activeMenu = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = if (isDark) StealthWhite else StealthBlack) }
                        Text(activeMenu!!.uppercase(), color = if (isDark) StealthWhite else StealthBlack, style = MaterialTheme.typography.titleLarge)
                    }
                    when(activeMenu) {
                        "config" -> ServerConfigMenu(server, viewModel) { activeMenu = null }
                        "users" -> UserManagementScreen(viewModel)
                        "services" -> ServerServicesMenu(server, viewModel) { activeMenu = null }
                    }
                }
            }
        }
    }
}

@Composable
fun ServerConfigMenu(server: ServerConfig, viewModel: FileViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLimited = server.apiToken.isBlank() && !server.memoryKey.isNullOrBlank()
    
    var name by remember { mutableStateOf(server.name) }
    var ip by remember { mutableStateOf(server.ip) }
    var port by remember { mutableStateOf(server.port.toString()) }
    var user by remember { mutableStateOf(server.user) }
    var auth by remember { mutableStateOf(server.auth) }
    var token by remember { mutableStateOf(server.apiToken) }
    var memoryKey by remember { mutableStateOf(server.memoryKey ?: "") }
    var isSyncing by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text("IP Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, modifier = Modifier.fillMaxWidth())
        
        if (!isLimited) {
            OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("SSH User") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = auth, onValueChange = { auth = it }, label = { Text("SSH Auth") }, modifier = Modifier.fillMaxWidth())
            
            Button(
                onClick = { 
                    isSyncing = true
                    scope.launch {
                        val remote = SshManager().fetchRemoteConfig(ip, user, auth)
                        if (remote != null) {
                            token = remote.apiToken ?: token
                            port = remote.port ?: port
                            Toast.makeText(context, "Синхронизировано!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "SSH ошибка", Toast.LENGTH_SHORT).show()
                        }
                        isSyncing = false
                    }
                }, 
                modifier = Modifier.fillMaxWidth().height(48.dp), 
                colors = ButtonDefaults.buttonColors(containerColor = StealthGrey),
                enabled = !isSyncing
            ) { 
                if (isSyncing) CircularProgressIndicator(modifier = Modifier.size(24.dp), color = StealthWhite)
                else Text("СИНХРОНИЗИРОВАТЬ ПО SSH", color = StealthWhite, fontSize = 12.sp) 
            }

            OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Api Token") }, modifier = Modifier.fillMaxWidth())
        }
        
        if (isLimited || memoryKey.isNotEmpty()) {
            OutlinedTextField(value = memoryKey, onValueChange = { memoryKey = it }, label = { Text("Memory Key") }, modifier = Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(16.dp))
        Button(onClick = { 
            val upd = server.copy(name=name, ip=ip, port=port.toIntOrNull()?:8443, user=user, auth=auth, apiToken=token, memoryKey = memoryKey.ifBlank { null })
            viewModel.addOrUpdateServer(upd, context)
            onDismiss()
        }, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) { Text("SAVE CHANGES", fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun ServerServicesMenu(server: ServerConfig, viewModel: FileViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = viewModel.appLanguage.value
    var status by remember { mutableStateOf("") }
    var showDeleteUserDialog by remember { mutableStateOf(false) }
    var keyIdToDelete by remember { mutableStateOf("") }
    
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { u -> viewModel.updateSoftwareCustom(server, u, context) { msg -> status = msg } }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { viewModel.serviceAction(server, "restart", context) { status = it } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { Text("RESTART SERVICE", color = StealthWhite) }
        Button(onClick = { viewModel.setupVps(server, context) { status = it } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { Text("RE-INSTALL BINARY", color = StealthWhite) }
        Button(onClick = { launcher.launch("*/*") }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { Text("INSTALL FROM LOCAL FILE", color = StealthWhite) }
        Button(onClick = { viewModel.serviceAction(server, "clear_storage", context) { status = it } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { Text("CLEAR STORAGE/DB", color = StealthWhite) }
        
        // Кнопка удаления пользователя через SSH
        Button(onClick = { showDeleteUserDialog = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthGrey)) { 
            Text(if(lang=="ru") "УДАЛИТЬ ПОЛЬЗОВАТЕЛЯ (SSH)" else "DELETE USER (SSH)", color = StealthWhite) 
        }

        Spacer(Modifier.height(20.dp))
        Button(onClick = { viewModel.serviceAction(server, "delete", context) { status = it } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthRed)) { 
            Text(if(lang=="ru") "ОЧИСТИТЬ СЕРВИС С VPS" else "DELETE SERVICE FROM VPS", color = StealthWhite) 
        }
        
        if (status.isNotEmpty()) Text(status, color = if(status.contains("Error", ignoreCase = true)) StealthRed else Color.Green, fontSize = 11.sp)
    }

    if (showDeleteUserDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteUserDialog = false },
            containerColor = if (viewModel.isDarkTheme.value) StealthSurface else StealthWhite,
            title = { Text(if(lang=="ru") "Удаление пользователя" else "Delete User", color = if(viewModel.isDarkTheme.value) StealthWhite else StealthBlack) },
            text = { 
                Column {
                    Text(if(lang=="ru") "Введите Key ID пользователя:" else "Enter User Key ID:", color = if(viewModel.isDarkTheme.value) StealthWhite else StealthBlack)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = keyIdToDelete, onValueChange = { keyIdToDelete = it }, label = { Text("Key ID") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { 
                TextButton(onClick = { 
                    if(keyIdToDelete.isNotBlank()){ 
                        viewModel.deleteUserViaSsh(context, keyIdToDelete) { status = it }
                        showDeleteUserDialog = false 
                    } 
                }) { Text("DELETE", color = StealthRed) } 
            },
            dismissButton = { TextButton(onClick = { showDeleteUserDialog = false }) { Text("CANCEL") } }
        )
    }
}
