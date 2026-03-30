package com.example.cloudf

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.cloudf.CryptoUtils.to32Bytes
import com.example.cloudf.CryptoUtils.toKeyId
import okhttp3.*
import okio.ByteString
import okio.ByteString.Companion.toByteString
import javax.crypto.Cipher

class TerminalService : Service() {
    private val binder = TerminalBinder()
    private var webSocket: WebSocket? = null
    private var trafficKey: ByteArray? = null
    private var listener: TerminalListener? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        const val CHANNEL_ID = "terminal_channel"
        const val NOTIFICATION_ID = 2
        private const val TAG = "TerminalService"
    }

    interface TerminalListener {
        fun onOutput(text: String)
        fun onStateChanged(connected: Boolean)
    }

    inner class TerminalBinder : Binder() {
        fun getService(): TerminalService = this@TerminalService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        // Мгновенный запуск foreground, чтобы система не убила сервис
        startForeground(NOTIFICATION_ID, createNotification("Terminal background service active"))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Terminal Session", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_headset)
            .setContentTitle("AtlantCloud Terminal")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    fun connect(server: ServerConfig, apiToken: String, listener: TerminalListener) {
        this.listener = listener
        this.trafficKey = apiToken.to32Bytes()
        
        val client = RetrofitInstance.getUnsafeOkHttpClient()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .pingInterval(30, java.util.concurrent.TimeUnit.SECONDS)
            .build()
            
        val url = "ws://${server.ip}:${server.port}/ws"
        val keyId = apiToken.toKeyId()
        
        // ВАЖНО: Используем чистый keyId, как в работавшей версии
        val request = Request.Builder()
            .url(url)
            .addHeader("X-Auth-Key-ID", keyId)
            .build()
            
        Log.d(TAG, "Connecting to $url with KeyID: $keyId")
            
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                mainHandler.post { 
                    listener.onStateChanged(true)
                    listener.onOutput("\n--- Session Started ---\n")
                }
            }
            
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val data = bytes.toByteArray()
                if (data.size > 16) {
                    val iv = data.sliceArray(0 until 16)
                    val ciphertext = data.sliceArray(16 until data.size)
                    try {
                        val key = trafficKey ?: return
                        val decrypted = CryptoUtils.getCipher(Cipher.DECRYPT_MODE, key, iv).doFinal(ciphertext)
                        val text = String(decrypted)
                            .replace(Regex("\u001B\\][0-9];.*?\u0007"), "")
                            .replace(Regex("\u001B\\[[?0-9;]*[a-zA-Z]"), "")
                        mainHandler.post { listener.onOutput(text) }
                    } catch (e: Exception) {
                        Log.e(TAG, "Decryption error: ${e.message}")
                    }
                }
            }
            
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val errorMsg = if (response != null) "HTTP ${response.code} ${response.message}" else t.message
                mainHandler.post { 
                    listener.onOutput("\n--- Connection Error ---\n$errorMsg\n")
                    listener.onStateChanged(false)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                mainHandler.post { 
                    listener.onOutput("\n--- Session Closed ---\n")
                    listener.onStateChanged(false)
                }
            }
        })
    }

    fun sendCommand(cmd: String) {
        val ws = webSocket ?: return
        val key = trafficKey ?: return
        // Отправка должна быть в фоновом потоке
        Thread {
            try {
                val iv = CryptoUtils.generateRandomIv()
                val encrypted = CryptoUtils.getCipher(Cipher.ENCRYPT_MODE, key, iv).doFinal(cmd.toByteArray())
                ws.send((iv + encrypted).toByteString())
            } catch (e: Exception) {
                Log.e(TAG, "Send error: ${e.message}")
            }
        }.start()
    }

    fun disconnect() {
        webSocket?.close(1000, "User disconnect")
        webSocket = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
}
