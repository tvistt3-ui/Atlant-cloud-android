package com.example.cloudf

import android.app.*
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import com.example.cloudf.CryptoUtils.toHex
import com.example.cloudf.CryptoUtils.to32Bytes
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.InputStream
import android.os.Environment

object TransferProgress {
    val currentProgress = mutableStateOf<Float?>(null)
}

class TransferService : Service() {
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private val gson = Gson()
    
    companion object {
        const val CHANNEL_ID = "transfer_channel"
        const val ACTION_UPLOAD = "action_upload"
        const val ACTION_DOWNLOAD = "action_download"
        const val ACTION_FINISHED = "com.example.cloudf.TRANSFER_FINISHED"
        
        fun startUpload(context: Context, serverId: String, uri: String, path: String?, isRoot: Boolean = false) {
            val intent = Intent(context, TransferService::class.java).apply {
                action = ACTION_UPLOAD
                putExtra("serverId", serverId)
                putExtra("uri", uri)
                putExtra("path", path)
                putExtra("isRoot", isRoot)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun startDownload(context: Context, serverId: String, fileName: String, isRoot: Boolean) {
            val intent = Intent(context, TransferService::class.java).apply {
                action = ACTION_DOWNLOAD
                putExtra("serverId", serverId)
                putExtra("fileName", fileName)
                putExtra("isRoot", isRoot)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }
    }

    override fun onBind(p0: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "File Transfer", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val serverId = intent?.getStringExtra("serverId") ?: return START_NOT_STICKY
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("AtlantCloud")
            .setContentText("Initializing...")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        startForeground(1, notification)

        when (intent.action) {
            ACTION_UPLOAD -> {
                val uriStr = intent.getStringExtra("uri") ?: return START_NOT_STICKY
                val path = intent.getStringExtra("path")
                val isRoot = intent.getBooleanExtra("isRoot", false)
                performUpload(serverId, Uri.parse(uriStr), path, isRoot)
            }
            ACTION_DOWNLOAD -> {
                val fileName = intent.getStringExtra("fileName") ?: return START_NOT_STICKY
                val isRoot = intent.getBooleanExtra("isRoot", false)
                performDownload(serverId, fileName, isRoot)
            }
        }

        return START_NOT_STICKY
    }

    private suspend fun waitForNetwork() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        while (true) {
            val nw = cm.activeNetwork
            val actNw = cm.getNetworkCapabilities(nw)
            if (actNw != null && (actNw.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || 
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) || 
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return
            delay(100)
        }
    }

    private fun performUpload(serverId: String, uri: Uri, targetPath: String?, isRoot: Boolean) {
        serviceScope.launch {
            waitForNetwork()
            val server = getServer(serverId) ?: return@launch
            try {
                val fileName = getFileName(uri)
                val iv = CryptoUtils.generateRandomIv()
                
                var cleanPath = targetPath?.replace('\\', '/') ?: "/"
                if (isRoot) {
                    if (!cleanPath.startsWith("/")) cleanPath = "/$cleanPath"
                    // Удаляем лишний слеш в конце, если это не корень
                    if (cleanPath.length > 1 && cleanPath.endsWith("/")) {
                        cleanPath = cleanPath.substring(0, cleanPath.length - 1)
                    }
                } else {
                    cleanPath = cleanPath.trim('/')
                    if (cleanPath.startsWith("storage/", ignoreCase = true)) {
                        cleanPath = cleanPath.substring(8).trim('/')
                    }
                }
                
                val effectiveKey = if (!server.apiToken.isNullOrBlank()) server.apiToken else server.memoryKey ?: return@launch
                val effectiveKeyBytes = effectiveKey.to32Bytes()

                // Используем "upload" для обоих режимов, сервер определяет root по начальному / в пути
                val metaReq = EncryptedRequestWrapper(
                    command = "upload",
                    param = cleanPath
                )
                
                val (encryptedMeta, metaIv) = CryptoUtils.encrypt(gson.toJson(metaReq).toByteArray(Charsets.UTF_8), effectiveKeyBytes)
                val metaBody = encryptedMeta.toHex().toRequestBody("text/plain".toMediaTypeOrNull())

                val requestBody = ProgressRequestBody(
                    contentType = "application/octet-stream".toMediaTypeOrNull(),
                    contentResolver = contentResolver,
                    uri = uri,
                    key = effectiveKey,
                    iv = iv
                ) { progress ->
                    TransferProgress.currentProgress.value = progress
                    updateNotification("Uploading: $fileName", (progress * 100).toInt())
                }
                
                val part = MultipartBody.Part.createFormData("file", fileName, requestBody)
                val res = RetrofitInstance.getApi(this@TransferService, server).uploadFile(
                    iv = iv.toHex(),
                    metaIv = metaIv.toHex(),
                    meta = metaBody,
                    file = part
                )
                
                if (res.isSuccessful) {
                    showFinalNotification("Finished", "File $fileName uploaded to ${if(isRoot) "System" else "Storage"}")
                    sendBroadcast(Intent(ACTION_FINISHED).apply {
                        setPackage(packageName)
                        putExtra("status", "success"); putExtra("type", "upload"); putExtra("name", fileName) 
                    })
                } else {
                    showFinalNotification("Upload Error", res.errorBody()?.string() ?: "Error: ${res.code()}")
                }
            } catch (e: Exception) {
                showFinalNotification("Error", e.message ?: "Unknown error")
            } finally {
                TransferProgress.currentProgress.value = null
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
            }
        }
    }

    private fun performDownload(serverId: String, fileName: String, isRoot: Boolean) {
        serviceScope.launch {
            waitForNetwork()
            val server = getServer(serverId) ?: return@launch
            try {
                val api = RetrofitInstance.getApi(this@TransferService, server)
                var cleanParam = fileName.replace('\\', '/')
                if (!isRoot && cleanParam.startsWith("storage/", ignoreCase = true)) {
                    cleanParam = cleanParam.substring(8).trim('/')
                }

                val effectiveKey = if (!server.apiToken.isNullOrBlank()) server.apiToken else server.memoryKey ?: return@launch
                val req = EncryptedRequestWrapper(
                    command = if (isRoot) "root_get" else "download",
                    param = cleanParam
                )
                
                val response = if (isRoot) api.rootDownload(req) else api.downloadFile(req)

                if (response.isSuccessful && response.body() != null) {
                    val name = fileName.split("/").last()
                    val totalSize = response.body()!!.contentLength()
                    val input = response.body()!!.byteStream()

                    val savedUri = saveToDownloadsWithProgress(name, input, totalSize)
                    if (savedUri != null) {
                        showFinalNotification("Downloaded", name, savedUri, savedUri.getMimeType(this@TransferService))
                        sendBroadcast(Intent(ACTION_FINISHED).apply {
                            setPackage(packageName)
                            putExtra("status", "success"); putExtra("type", "download"); putExtra("name", name)
                            putExtra("uri", savedUri.toString()); putExtra("mime", savedUri.getMimeType(this@TransferService))
                        })
                    }
                } else {
                    showFinalNotification("Download Error", response.errorBody()?.string() ?: "Error: ${response.code()}")
                }
            } catch (e: Exception) {
                showFinalNotification("Error", e.message ?: "Unknown error")
            } finally {
                TransferProgress.currentProgress.value = null
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
            }
        }
    }

    private fun saveToDownloadsWithProgress(name: String, input: InputStream, total: Long): Uri? {
        return try {
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast(".", "")) ?: "application/octet-stream")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
            uri?.let { targetUri ->
                contentResolver.openOutputStream(targetUri)?.use { out ->
                    val buffer = ByteArray(65536)
                    var bytesRead: Int
                    var totalRead = 0L
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        out.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        if (total > 0) {
                            val progress = totalRead.toFloat() / total
                            TransferProgress.currentProgress.value = progress
                            updateNotification("Downloading: $name", (progress * 100).toInt())
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cv.clear(); cv.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    contentResolver.update(targetUri, cv, null, null)
                }
                targetUri
            }
        } catch (e: Exception) { null }
    }

    private fun getServer(id: String): ServerConfig? {
        val prefs = getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE)
        val serversJson = prefs.getString("server_list_json", "[]") ?: "[]"
        val type = object : TypeToken<List<ServerConfig>>() {}.type
        val servers: List<ServerConfig> = gson.fromJson(serversJson, type)
        return servers.find { it.id == id }
    }

    private fun updateNotification(text: String, progress: Int) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1, NotificationCompat.Builder(this, CHANNEL_ID).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(text).setProgress(100, progress, false).setOngoing(true).build())
    }

    private fun showFinalNotification(title: String, text: String, uri: Uri? = null, mime: String? = null) {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text)).setAutoCancel(true)
        if (uri != null && mime != null) {
            val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, mime); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            builder.setContentIntent(PendingIntent.getActivity(this, System.currentTimeMillis().toInt(), intent, PendingIntent.FLAG_IMMUTABLE))
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    private fun getFileName(uri: Uri): String {
        return contentResolver.query(uri, null, null, null, null)?.use {
            val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && nameIndex != -1) it.getString(nameIndex) else null
        } ?: "file_${System.currentTimeMillis()}"
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }
}
