package com.example.cloudf

import android.util.Log
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.util.Properties

data class SshResult(val output: String, val newPath: String)

data class RemoteConfig(
    val apiToken: String?,
    val port: String?
)

class SshManager {
    private val jsch = JSch()

    private suspend fun notify(onProgress: (String) -> Unit, message: String) {
        withContext(Dispatchers.Main) { onProgress(message) }
    }

    suspend fun setupServer(
        host: String,
        user: String,
        authString: String,
        apiToken: String,
        port: String,
        masterKey: String? = null,
        customUrl: String? = null,
        localStream: InputStream? = null,
        onProgress: (String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        var session: Session? = null
        try {
            notify(onProgress, "Подключение к $host...")
            val s = createSession(host, user, authString)
            s.connect(15000)
            session = s

            val cmdPrefix = if (user == "root") "" else "sudo "
            
            notify(onProgress, "Остановка старых служб...")
            executeCommandInternal(s, "${cmdPrefix}systemctl stop cloudf || true")
            
            notify(onProgress, "Загрузка серверного модуля...")
            val url = customUrl ?: "https://github.com/tvistt3-ui/cloud/raw/main/cloudapp"
            executeCommandInternal(s, "${cmdPrefix}mkdir -p /usr/local/bin")
            executeCommandInternal(s, "${cmdPrefix}wget -q -O /usr/local/bin/cloudapp $url")
            executeCommandInternal(s, "${cmdPrefix}chmod +x /usr/local/bin/cloudapp")

            notify(onProgress, "Инициализация администратора...")
            val createAdminCmd = "${cmdPrefix}/usr/local/bin/cloudapp -create-user \"$apiToken\" -name \"Administrator\" -role \"admin\" -quota 1000"
            executeCommandInternal(s, createAdminCmd)

            notify(onProgress, "Настройка системной службы...")
            installServiceInternal(s, cmdPrefix, apiToken, port)

            notify(onProgress, "Установка завершена успешно!")
            true
        } catch (e: Exception) {
            notify(onProgress, "Ошибка: ${e.localizedMessage}")
            false
        } finally {
            session?.disconnect()
        }
    }

    suspend fun fetchRemoteConfig(host: String, user: String, auth: String): RemoteConfig? = withContext(Dispatchers.IO) {
        var session: Session? = null
        try {
            val s = createSession(host, user, auth)
            s.connect(10000)
            session = s
            val cmdPrefix = if (user == "root") "" else "sudo "
            
            val searchCmd = "${cmdPrefix}find /root /home -name \"config.json\" -path \"*/app_data/*\" 2>/dev/null | head -n 1"
            val configPath = executeCommandInternal(s, searchCmd).trim()
            
            if (configPath.isNotEmpty()) {
                val content = executeCommandInternal(s, "${cmdPrefix}cat $configPath").trim()
                if (content.startsWith("{")) {
                    val json = JSONObject(content)
                    return@withContext RemoteConfig(
                        json.optString("api_token"),
                        json.optString("port")
                    )
                }
            }
        } catch (e: Exception) { Log.e("SshManager", "Fetch error: ${e.message}") }
        finally { session?.disconnect() }
        null
    }

    private fun installServiceInternal(session: Session, cmdPrefix: String, apiToken: String, port: String) {
        val flags = "-apitoken=$apiToken -port=$port"
        val workDir = if (session.userName == "root") "/root" else "/home/${session.userName}"

        val service = """
            [Unit]
            Description=AtlantCloud Server
            After=network.target

            [Service]
            ExecStart=/usr/local/bin/cloudapp $flags
            Restart=always
            User=${session.userName}
            WorkingDirectory=$workDir

            [Install]
            WantedBy=multi-user.target
        """.trimIndent()
        
        executeCommandInternal(session, "echo '$service' | ${cmdPrefix}tee /etc/systemd/system/cloudf.service")
        executeCommandInternal(session, "${cmdPrefix}systemctl daemon-reload")
        executeCommandInternal(session, "${cmdPrefix}systemctl restart cloudf")
    }

    private fun createSession(host: String, user: String, auth: String): Session {
        val jschInstance = JSch()
        if (auth.contains("-----BEGIN")) jschInstance.addIdentity("key", auth.trim().toByteArray(), null, null)
        val session = jschInstance.getSession(user, host, 22)
        if (!auth.contains("-----BEGIN")) session.setPassword(auth)
        val config = Properties()
        config["StrictHostKeyChecking"] = "no"
        session.setConfig(config)
        return session
    }

    private fun executeCommandInternal(session: Session, command: String): String {
        val channel = session.openChannel("exec") as ChannelExec
        channel.setCommand(command)
        val inputStream = channel.inputStream
        channel.connect()
        val result = StringBuilder()
        val buffer = ByteArray(1024)
        while (true) {
            while (inputStream.available() > 0) {
                val i = inputStream.read(buffer, 0, 1024)
                if (i < 0) break
                result.append(String(buffer, 0, i))
            }
            if (channel.isClosed) {
                if (inputStream.available() > 0) continue
                break
            }
            Thread.sleep(100)
        }
        channel.disconnect()
        return result.toString()
    }
    
    suspend fun serviceAction(host: String, user: String, auth: String, action: String, onProgress: (String) -> Unit): Boolean = withContext(Dispatchers.IO) {
        var session: Session? = null
        try {
            val s = createSession(host, user, auth); s.connect(10000); session = s
            val cmdPrefix = if (user == "root") "" else "sudo "
            when(action) {
                "restart" -> {
                    notify(onProgress, "Перезапуск сервиса...")
                    executeCommandInternal(s, "${cmdPrefix}systemctl restart cloudf")
                }
                "stop" -> {
                    notify(onProgress, "Остановка сервиса...")
                    executeCommandInternal(s, "${cmdPrefix}systemctl stop cloudf")
                }
                "delete" -> {
                    notify(onProgress, "Остановка сервиса...")
                    executeCommandInternal(s, "${cmdPrefix}systemctl stop cloudf || true")
                    executeCommandInternal(s, "${cmdPrefix}systemctl disable cloudf || true")
                    
                    notify(onProgress, "Удаление файлов сервиса...")
                    executeCommandInternal(s, "${cmdPrefix}rm -f /etc/systemd/system/cloudf.service")
                    executeCommandInternal(s, "${cmdPrefix}systemctl daemon-reload")
                    
                    notify(onProgress, "Удаление бинарного файла...")
                    executeCommandInternal(s, "${cmdPrefix}rm -f /usr/local/bin/cloudapp")
                    
                    notify(onProgress, "Очистка завершена успешно")
                }
            }
            true
        } catch (e: Exception) { 
            notify(onProgress, "Ошибка SSH: ${e.localizedMessage}")
            false 
        }
        finally { session?.disconnect() }
    }

    suspend fun deleteUserViaSsh(host: String, user: String, auth: String, keyId: String, onProgress: (String) -> Unit): Boolean = withContext(Dispatchers.IO) {
        var session: Session? = null
        try {
            val s = createSession(host, user, auth); s.connect(10000); session = s
            val cmdPrefix = if (user == "root") "" else "sudo "
            notify(onProgress, "Удаление пользователя $keyId...")
            executeCommandInternal(s, "${cmdPrefix}/usr/local/bin/cloudapp -delete-user $keyId")
            notify(onProgress, "Готово")
            true
        } catch (e: Exception) {
            notify(onProgress, "Ошибка: ${e.localizedMessage}")
            false
        } finally {
            session?.disconnect()
        }
    }
}
