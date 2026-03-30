package com.example.cloudf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudf.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SshConsoleScreen(viewModel: FileViewModel, onOpenMenu: () -> Unit) {
    var command by remember { mutableStateOf("") }
    val output by viewModel.sshOutput
    val scrollState = rememberScrollState()
    val isDark = viewModel.isDarkTheme.value
    val isWsMode by viewModel.isWebSocketMode
    val isWsConnected by viewModel.isWsConnected
    val textSize by viewModel.terminalTextSize
    val context = LocalContext.current
    
    LaunchedEffect(output) { 
        if (output.isNotEmpty()) {
            scrollState.animateScrollTo(scrollState.maxValue) 
        }
    }
    
    LaunchedEffect(isWsMode) {
        if (isWsMode) viewModel.startWebSocket(context)
        else viewModel.stopWebSocket()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = { 
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite), 
                title = { 
                    Column {
                        Text("Terminal", color = if (isDark) StealthWhite else StealthBlack, fontSize = 16.sp)
                        Text(
                            if(isWsMode) (if(isWsConnected) "Interactive (PTY Connected)" else "Connecting...") 
                            else "Classic (HTTP)", 
                            color = if(isWsConnected) Color.Green else StealthMuted, 
                            fontSize = 10.sp
                        )
                    }
                }, 
                navigationIcon = { 
                    IconButton(onClick = onOpenMenu) { 
                        Icon(Icons.Default.Menu, null, tint = if (isDark) StealthWhite else StealthBlack) 
                    } 
                },
                actions = {
                    IconButton(onClick = { viewModel.terminalTextSize.value += 1f; viewModel.saveTerminalSettings(context) }) {
                        Icon(Icons.Default.Add, "Zoom In", tint = if (isDark) StealthWhite else StealthBlack)
                    }
                    IconButton(onClick = { if(textSize > 6f) viewModel.terminalTextSize.value -= 1f; viewModel.saveTerminalSettings(context) }) {
                        Icon(Icons.Default.Remove, "Zoom Out", tint = if (isDark) StealthWhite else StealthBlack)
                    }
                    
                    Switch(
                        checked = isWsMode,
                        onCheckedChange = { viewModel.isWebSocketMode.value = it },
                        modifier = Modifier.padding(horizontal = 8.dp),
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Green)
                    )
                    
                    IconButton(onClick = { 
                        if (isWsMode) {
                            viewModel.stopWebSocket()
                            viewModel.sshOutput.value = "Session killed. Restarting...\n"
                            viewModel.startWebSocket(context)
                        } else {
                            viewModel.sshOutput.value = "Console cleared...\n" 
                        }
                    }) {
                        Icon(if(isWsMode) Icons.Default.Refresh else Icons.Default.DeleteSweep, "Reset", tint = if (isDark) StealthWhite else StealthBlack)
                    }
                }
            ) 
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding() // Клавиатура сжимает контент, а не сдвигает его
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(if (isDark) Color.Black else Color(0xFFF0F0F0))
                    .padding(8.dp)
                    .verticalScroll(scrollState)
            ) { 
                Text(
                    text = output, 
                    color = if (isDark) Color.Green else Color(0xFF006400), 
                    fontFamily = FontFamily.Monospace, 
                    fontSize = textSize.sp 
                ) 
            }
            
            if (isWsMode && isWsConnected) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val keys = listOf("ESC", "TAB", "CTRL_C", "UP", "DOWN", "LEFT", "RIGHT")
                    keys.forEach { key ->
                        Button(
                            onClick = { viewModel.sendSpecialKey(key) },
                            modifier = Modifier.height(32.dp).weight(1f, fill = false),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StealthGrey),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                        ) {
                            Text(key.replace("CTRL_", "^"), fontSize = 9.sp, color = Color.White)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = command, 
                    onValueChange = { command = it }, 
                    modifier = Modifier.weight(1f), 
                    placeholder = { Text("Type here...") }, 
                    singleLine = true, 
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), 
                    keyboardActions = KeyboardActions(onSend = { 
                        if (command.isNotBlank()) { 
                            viewModel.runConsoleCommand(command)
                            command = "" 
                        } 
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = if(isDark) Color.White else Color.Black,
                        unfocusedTextColor = if(isDark) Color.White else Color.Black,
                        cursorColor = if(isDark) Color.White else Color.Black
                    )
                )
                IconButton(onClick = { 
                    if (command.isNotBlank()) { 
                        viewModel.runConsoleCommand(command)
                        command = "" 
                    } 
                }) { 
                    Icon(Icons.AutoMirrored.Filled.Send, null, tint = if (isDark) StealthWhite else StealthBlack) 
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
