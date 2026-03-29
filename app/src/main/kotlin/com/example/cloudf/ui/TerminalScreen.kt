package com.example.cloudf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    
    LaunchedEffect(output) { 
        if (output.isNotEmpty()) {
            scrollState.animateScrollTo(scrollState.maxValue) 
        }
    }
    
    Scaffold(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = { 
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite), 
                title = { Text("Terminal", color = if (isDark) StealthWhite else StealthBlack) }, 
                navigationIcon = { 
                    IconButton(onClick = onOpenMenu) { 
                        Icon(Icons.Default.Menu, null, tint = if (isDark) StealthWhite else StealthBlack) 
                    } 
                },
                actions = {
                    IconButton(onClick = { viewModel.sshOutput.value = "Console cleared...\n" }) {
                        Icon(Icons.Default.DeleteSweep, "Clear Console", tint = if (isDark) StealthWhite else StealthBlack)
                    }
                }
            ) 
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().background(StealthBlack).padding(8.dp).verticalScroll(scrollState)) { 
                Text(output, color = Color.Green, fontFamily = FontFamily.Monospace, fontSize = 12.sp) 
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = command, 
                    onValueChange = { command = it }, 
                    modifier = Modifier.weight(1f), 
                    placeholder = { Text("Command...") }, 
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
        }
    }
}
