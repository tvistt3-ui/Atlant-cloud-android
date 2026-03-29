package com.example.cloudf.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudf.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SetupServerScreen(viewModel: FileViewModel) {
    val context = LocalContext.current
    var inviteKey by remember { mutableStateOf("") }
    var isSelfHosted by remember { mutableStateOf(false) }

    if (!isSelfHosted) {
        Column(modifier = Modifier.fillMaxSize().background(StealthBlack).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("ATLANT CLOUD", color = StealthWhite, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(48.dp))
            OutlinedTextField(value = inviteKey, onValueChange = { inviteKey = it }, label = { Text("Invite Key") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StealthWhite, unfocusedTextColor = StealthWhite))
            Button(onClick = { 
                val s = viewModel.parseInviteKey(inviteKey)
                if (s != null) { viewModel.serverList.add(s); viewModel.saveServers(context); viewModel.selectServer(s, context) }
                else { Toast.makeText(context, "Invalid Key", Toast.LENGTH_SHORT).show() }
            }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), colors = ButtonDefaults.buttonColors(containerColor = StealthWhite, contentColor = StealthBlack)) { Text("CONNECT") }
            TextButton(onClick = { isSelfHosted = true }, modifier = Modifier.padding(top = 16.dp)) { Text("SELF-HOSTED SETUP", color = StealthMuted) }
        }
    } else {
        var name by remember { mutableStateOf("Atlant-1") }
        var ip by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("8443") }
        var user by remember { mutableStateOf("root") }
        var auth by remember { mutableStateOf("") }
        var token by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("Ready") }
        val scope = rememberCoroutineScope()

        Column(modifier = Modifier.fillMaxSize().background(StealthBlack).padding(24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("DEPLOYMENT", color = StealthWhite, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(30.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Node Name") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StealthWhite, unfocusedTextColor = StealthWhite))
            OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text("IP Address") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StealthWhite, unfocusedTextColor = StealthWhite))
            OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("API Port") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StealthWhite, unfocusedTextColor = StealthWhite))
            OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("SSH User") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StealthWhite, unfocusedTextColor = StealthWhite))
            OutlinedTextField(value = auth, onValueChange = { auth = it }, label = { Text("SSH Auth") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StealthWhite, unfocusedTextColor = StealthWhite))
            OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Admin API Token (optional)") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StealthWhite, unfocusedTextColor = StealthWhite))
            Spacer(Modifier.height(32.dp))
            Button(onClick = { 
                val s = ServerConfig(id = java.util.UUID.randomUUID().toString(), name = name, ip = ip, port = port.toIntOrNull() ?: 8443, user = user, auth = auth, apiToken = token)
                viewModel.setupVps(s, context) { msg -> scope.launch(Dispatchers.Main) { status = msg } } 
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StealthWhite, contentColor = StealthBlack)) { Text("DEPLOY NOW") }
            TextButton(onClick = { isSelfHosted = false }) { Text("BACK", color = StealthMuted) }
            Text(status, color = StealthMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 16.dp))
        }
    }
}
