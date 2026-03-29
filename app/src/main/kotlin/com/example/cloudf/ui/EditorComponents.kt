package com.example.cloudf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudf.FileViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditorScreen(viewModel: FileViewModel) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    var content by viewModel.editingContent
    val fileName = viewModel.editingFileName.value.split("/").last()

    Scaffold(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = if (isDark) StealthBlack else StealthWhite,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) StealthBlack else StealthWhite),
                title = { Text(fileName, color = if (isDark) StealthWhite else StealthBlack, fontSize = 16.sp) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.isEditorMode.value = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = if (isDark) StealthWhite else StealthBlack)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.saveEditedFile(context) }) {
                        Icon(Icons.Filled.Save, null, tint = if (isDark) StealthWhite else StealthBlack)
                    }
                }
            )
        }
    ) { padding ->
        TextField(
            value = content,
            onValueChange = { content = it },
            modifier = Modifier.fillMaxSize().padding(padding),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = if (isDark) StealthBlack else StealthWhite,
                unfocusedContainerColor = if (isDark) StealthBlack else StealthWhite,
                focusedTextColor = if (isDark) StealthWhite else StealthBlack,
                unfocusedTextColor = if (isDark) StealthWhite else StealthBlack,
                cursorColor = Color.Green
            ),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            placeholder = { Text("Начните печатать...") }
        )
    }
}
