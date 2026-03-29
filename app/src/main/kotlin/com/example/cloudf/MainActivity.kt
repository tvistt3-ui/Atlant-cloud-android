package com.example.cloudf

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.compose.LocalImageLoader
import com.example.cloudf.ui.*
import com.example.cloudf.ui.theme.CloudFTheme

class MainActivity : ComponentActivity() {
    private var transferReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RetrofitInstance.init(this)
        
        setContent {
            val viewModel: FileViewModel = viewModel()
            val context = LocalContext.current
            
            LaunchedEffect(Unit) {
                viewModel.checkConfig(context)
                transferReceiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        if (intent.action == TransferService.ACTION_FINISHED) {
                            val type = intent.getStringExtra("type")
                            val name = intent.getStringExtra("name") ?: "file"
                            if (type == "download") {
                                val uriStr = intent.getStringExtra("uri")
                                val mime = intent.getStringExtra("mime") ?: "application/octet-stream"
                                if (uriStr != null) {
                                    viewModel.onFileDownloaded(name, Uri.parse(uriStr), mime, context)
                                }
                            }
                            if (type == "upload") {
                                viewModel.fetchFileList(context)
                            }
                        }
                    }
                }
                val filter = IntentFilter(TransferService.ACTION_FINISHED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(transferReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    registerReceiver(transferReceiver, filter)
                }
            }

            val imageLoader = remember(viewModel.currentServer.value) {
                ImageLoader.Builder(context)
                    .okHttpClient { 
                        RetrofitInstance.getApi(context).let { 
                            // This is a bit hacky, but we need the interceptor for thumbnails
                            RetrofitInstance.getUnsafeOkHttpClientForCoil(viewModel.currentServer.value).build()
                        }
                    }
                    .build()
            }

            CompositionLocalProvider(LocalImageLoader provides imageLoader) {
                CloudFTheme(darkTheme = viewModel.isDarkTheme.value) {
                    Surface(modifier = Modifier.fillMaxSize(), color = if (viewModel.isDarkTheme.value) StealthBlack else StealthWhite) {
                        Scaffold(
                            snackbarHost = { SnackbarHost(viewModel.snackbarHostState) },
                            containerColor = androidx.compose.ui.graphics.Color.Transparent
                        ) { _ ->
                            when {
                                viewModel.isSetupMode.value -> SetupServerScreen(viewModel)
                                viewModel.isEditorMode.value -> TextEditorScreen(viewModel)
                                viewModel.currentControlServer.value != null -> ServerControlScreen(server = viewModel.currentControlServer.value!!, onBack = { viewModel.currentControlServer.value = null }, viewModel = viewModel)
                                viewModel.isSettingsMode.value -> ServerManagerScreen(viewModel)
                                viewModel.isGeneralSettingsMode.value -> GeneralSettingsScreen(viewModel)
                                viewModel.isDownloadsMode.value -> DownloadsHistoryScreen(viewModel)
                                viewModel.isUserManagementMode.value -> UserManagementScreen(viewModel)
                                else -> MainAppContent(viewModel)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        transferReceiver?.let { unregisterReceiver(it) }
    }
}
