package com.example.cloudf

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.widget.Toast
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloudf.CryptoUtils.toHex
import com.example.cloudf.CryptoUtils.to32Bytes
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class FileViewModel : ViewModel() {
    val allFiles = mutableStateOf<List<FileRecord>>(listOf())
    val rootFiles = mutableStateOf<List<RootFileInfo>>(listOf())
    val userQuota = mutableStateOf<UserQuotaInfo?>(null)
    
    val currentPath = mutableStateOf("/")
    val currentMode = mutableStateOf(AppMode.STORAGE)
    
    val isLoading = mutableStateOf(false)
    val isSetupMode = mutableStateOf(false) 
    val currentControlServer = mutableStateOf<ServerConfig?>(null)
    
    val isEditorMode = mutableStateOf(false)
    val editingFileName = mutableStateOf("")
    val editingContent = mutableStateOf("")
    val isLocalEdit = mutableStateOf(false)
    
    val serverList = mutableStateListOf<ServerConfig>()
    val currentServer = mutableStateOf<ServerConfig?>(null)
    val isDarkTheme = mutableStateOf(true) 
    val showThumbnails = mutableStateOf(true)
    val appLanguage = mutableStateOf("ru")
    
    val sshOutput = mutableStateOf("Console ready...\n")
    val currentSshPath = mutableStateOf("/")
    val serverStats = mutableStateOf<ServerStats?>(null)

    val downloadedFiles = mutableStateListOf<LocalFile>()
    val lastDownloadedFile = mutableStateOf<Pair<Uri, String>?>(null)
    
    val memoryUsers = mutableStateListOf<MemoryUser>()
    val thumbnailCache = mutableStateMapOf<String, Bitmap?>()
    private val loadingThumbs = ConcurrentHashMap.newKeySet<String>()
    
    val pickerFolders = mutableStateListOf<RootFileInfo>()
    val pickerPath = mutableStateOf("/")
    val pickerLoading = mutableStateOf(false)
    
    private val sshManager = SshManager()
    private val gson = Gson()
    val snackbarHostState = SnackbarHostState()

    // Derived state for better performance and consistency
    val isRootMode = derivedStateOf { currentMode.value == AppMode.SYSTEM }
    val isSshMode = derivedStateOf { currentMode.value == AppMode.TERMINAL }
    val isDownloadsMode = derivedStateOf { currentMode.value == AppMode.DOWNLOADS }
    val isSettingsMode = derivedStateOf { currentMode.value == AppMode.SERVERS }
    val isGeneralSettingsMode = derivedStateOf { currentMode.value == AppMode.SETTINGS }
    val isUserManagementMode = derivedStateOf { currentMode.value == AppMode.USER_MANAGEMENT }

    val displayItems = derivedStateOf {
        if (currentMode.value == AppMode.SYSTEM) {
            rootFiles.value.map { 
                if (it.is_dir) CloudItem.Folder(it.name, it.path)
                else CloudItem.File(FileRecord(filename = it.path, size = it.size, created = "", is_dir = false, name = it.name))
            }.sortedWith(compareBy({ !it.let { if (it is CloudItem.Folder) true else false } }, { when(it) { is CloudItem.Folder -> it.name.lowercase(); is CloudItem.File -> (it.record.name ?: "").lowercase() } }))
        } else if (currentMode.value == AppMode.STORAGE) {
            allFiles.value.map { file ->
                if (file.is_dir) CloudItem.Folder(file.name ?: file.filename?.substringAfterLast('/') ?: "Unknown", file.filename ?: "")
                else CloudItem.File(file)
            }.sortedWith(compareBy({ it is CloudItem.File }, { when(it) { is CloudItem.Folder -> it.name.lowercase(); is CloudItem.File -> (it.record.name ?: it.record.filename ?: "").lowercase() } }))
        } else emptyList()
    }

    fun setMode(mode: AppMode, context: Context? = null) {
        currentMode.value = mode
        if (mode == AppMode.STORAGE || mode == AppMode.SYSTEM) {
            currentPath.value = "/"
            context?.let { fetchFileList(it) }
        }
    }

    fun getDisplayItems(): List<CloudItem> = displayItems.value

    fun createRequest(command: String, param: String = ""): EncryptedRequestWrapper {
        val cleanParam = when {
            command == "exec" || command == "stats" || command == "generate_key" -> param
            command.startsWith("root_") || (command == "upload" && isRootMode.value) || (command == "mkdir" && isRootMode.value) || (command == "delete" && isRootMode.value) -> {
                if (param.startsWith("/")) param else "/$param"
            }
            else -> {
                param.trim('/')
            }
        }
        
        return EncryptedRequestWrapper(
            command = command,
            param = cleanParam,
            nonce = UUID.randomUUID().toString()
        )
    }

    fun parseInviteKey(key: String?): ServerConfig? {
        if (key.isNullOrBlank()) return null
        val trimmed = key.trim().replace("\n", "").replace("\r", "")
        try {
            val decoded = String(Base64.decode(trimmed, Base64.DEFAULT))
            if (decoded.contains(":")) {
                val parts = decoded.split(":")
                if (parts.size >= 3) {
                    val memKey = parts.drop(2).joinToString(":")
                    return ServerConfig(
                        id = UUID.randomUUID().toString(),
                        name = "Atlant Node",
                        ip = parts[0],
                        port = parts[1].toIntOrNull() ?: 8443,
                        user = "root", auth = "", apiToken = "",
                        memoryKey = memKey
                    )
                }
            }
        } catch (e: Exception) {}
        return null
    }

    fun generateFullInvite(memoryKey: String): String {
        val s = currentServer.value ?: return memoryKey
        val raw = "${s.ip}:${s.port}:$memoryKey"
        return Base64.encodeToString(raw.toByteArray(), Base64.NO_WRAP)
    }

    fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        return String.format(Locale.US, "%.1f %s", size / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
    }

    fun checkConfig(context: Context) {
        val prefs = context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE)
        isDarkTheme.value = prefs.getBoolean("dark_theme", true)
        showThumbnails.value = prefs.getBoolean("show_thumbnails", true)
        appLanguage.value = prefs.getString("language", "ru") ?: "ru"
        
        try {
            val uType = object : TypeToken<List<MemoryUser>>() {}.type
            val u: List<MemoryUser> = gson.fromJson(prefs.getString("memory_users_json", "[]"), uType) ?: emptyList()
            memoryUsers.clear(); memoryUsers.addAll(u)
        } catch(e: Exception) { Log.e("FileViewModel", "Error loading memory users", e) }

        try {
            val dType = object : TypeToken<List<Map<String, String>>>() {}.type
            val list: List<Map<String, String>> = gson.fromJson(prefs.getString("downloaded_files_json", "[]"), dType) ?: emptyList()
            downloadedFiles.clear()
            list.forEach { downloadedFiles.add(LocalFile(it["name"]!!, Uri.parse(it["uri"]!!), it["mime"]!!)) }
        } catch(e: Exception) { Log.e("FileViewModel", "Error loading downloaded files", e) }

        try {
            val sType = object : TypeToken<List<ServerConfig>>() {}.type
            val list: List<ServerConfig> = gson.fromJson(prefs.getString("server_list_json", "[]"), sType) ?: emptyList()
            serverList.clear(); serverList.addAll(list)
        } catch(e: Exception) { Log.e("FileViewModel", "Error loading server list", e) }
        
        val currentId = prefs.getString("current_server_id", null)
        currentServer.value = serverList.find { it.id == currentId } ?: serverList.firstOrNull()
        isSetupMode.value = serverList.isEmpty()
        
        if (currentServer.value != null) {
            fetchFileList(context)
            startStatsPolling(context)
        }
    }

    fun selectServer(server: ServerConfig, context: Context) {
        currentServer.value = server
        allFiles.value = emptyList(); rootFiles.value = emptyList(); serverStats.value = null; userQuota.value = null
        thumbnailCache.clear()
        RetrofitInstance.clearCache()
        context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE).edit().putString("current_server_id", server.id).apply()
        isSetupMode.value = false
        setMode(AppMode.STORAGE, context)
    }

    fun uploadFile(uri: Uri, contentResolver: ContentResolver, context: Context, targetFolder: String? = null) {
        val s = currentServer.value ?: return
        val rawPath = targetFolder ?: currentPath.value
        viewModelScope.launch { TransferService.startUpload(context, s.id, uri.toString(), rawPath, isRootMode.value) }
    }

    fun prepareNewFile(name: String) {
        editingFileName.value = if (currentPath.value.endsWith("/")) currentPath.value + name else currentPath.value + "/" + name
        editingContent.value = ""; isLocalEdit.value = false; isEditorMode.value = true
    }

    fun openFileInEditor(fileRecord: FileRecord, context: Context) {
        viewModelScope.launch {
            isLoading.value = true
            try {
                val api = RetrofitInstance.getApi(context)
                val cmd = if (isRootMode.value) "root_get" else "download"
                val pathToUse = fileRecord.filename ?: ""
                val req = createRequest(cmd, pathToUse)
                val response = if (isRootMode.value) api.rootGetText(req) else api.getFileText(req)
                
                if (response.isSuccessful) {
                    editingContent.value = response.body()?.string() ?: ""
                    editingFileName.value = fileRecord.filename ?: "Unknown"
                    isLocalEdit.value = false; isEditorMode.value = true
                }
            } catch (e: Exception) { withContext(Dispatchers.Main) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show() } }
            finally { isLoading.value = false }
        }
    }

    fun openLocalFileInEditor(localFile: LocalFile, context: Context) {
        viewModelScope.launch {
            try {
                editingContent.value = context.contentResolver.openInputStream(localFile.uri)?.bufferedReader()?.use { it.readText() } ?: ""
                editingFileName.value = localFile.name
                isLocalEdit.value = true; isEditorMode.value = true
            } catch(e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show() }
        }
    }

    fun saveEditedFile(context: Context) {
        if (isLocalEdit.value) {
            val file = downloadedFiles.find { it.name == editingFileName.value } ?: return
            try {
                context.contentResolver.openOutputStream(file.uri)?.use { it.write(editingContent.value.toByteArray()) }
                Toast.makeText(context, "Сохранено локально", Toast.LENGTH_SHORT).show(); isEditorMode.value = false
            } catch(e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show() }
            return
        }
        val s = currentServer.value ?: return
        viewModelScope.launch {
            isLoading.value = true
            try {
                val effectiveKey = if (!s.apiToken.isNullOrBlank()) s.apiToken else s.memoryKey ?: return@launch
                val effectiveKeyBytes = effectiveKey.to32Bytes()
                
                val targetPath = if (isRootMode.value) File(editingFileName.value).parent ?: "/" else currentPath.value
                val shortName = File(editingFileName.value).name
                val metaReq = createRequest("upload", targetPath)
                
                val (encryptedMeta, metaIv) = CryptoUtils.encrypt(gson.toJson(metaReq).toByteArray(Charsets.UTF_8), effectiveKeyBytes)
                val (encryptedFile, iv) = CryptoUtils.encrypt(editingContent.value.toByteArray(Charsets.UTF_8), effectiveKeyBytes)
                
                val metaBody = encryptedMeta.toHex().toRequestBody("text/plain".toMediaTypeOrNull())
                val filePart = MultipartBody.Part.createFormData("file", shortName, encryptedFile.toRequestBody("application/octet-stream".toMediaTypeOrNull()))
                val res = RetrofitInstance.getApi(context).uploadFile(iv = iv.toHex(), metaIv = metaIv.toHex(), meta = metaBody, file = filePart)
                
                if (res.isSuccessful) {
                    isEditorMode.value = false
                    Toast.makeText(context, "Сохранено", Toast.LENGTH_SHORT).show()
                    fetchFileList(context) 
                } else {
                    Toast.makeText(context, "Ошибка: ${res.errorBody()?.string()}", Toast.LENGTH_LONG).show() 
                }
            } catch (e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show() }
            finally { isLoading.value = false }
        }
    }

    fun fetchFileList(context: Context) {
        val s = currentServer.value ?: return
        viewModelScope.launch {
            isLoading.value = true
            try {
                val api = RetrofitInstance.getApi(context)
                val req = createRequest(if (isRootMode.value) "root_list" else "list", currentPath.value)
                val response = if (isRootMode.value) api.rootList(req) else api.listFiles(req)
                if (response.isSuccessful) {
                    val bodyStr = response.body()?.string()?.trim() ?: "[]"
                    
                    if (bodyStr == "null" || bodyStr == "[]") {
                        if (isRootMode.value) rootFiles.value = emptyList() else allFiles.value = emptyList()
                        return@launch
                    }

                    if (!bodyStr.startsWith("[") && !bodyStr.startsWith("{")) {
                        withContext(Dispatchers.Main) { Toast.makeText(context, bodyStr, Toast.LENGTH_LONG).show() }
                        if (isRootMode.value) rootFiles.value = emptyList() else allFiles.value = emptyList()
                        return@launch
                    }

                    if (isRootMode.value) {
                        val items = gson.fromJson<List<RootFileInfo>>(bodyStr, object : TypeToken<List<RootFileInfo>>() {}.type)
                        rootFiles.value = items ?: emptyList()
                    } else {
                        try {
                            val data: FileListResponse? = gson.fromJson(bodyStr, FileListResponse::class.java)
                            allFiles.value = data?.files ?: emptyList()
                            userQuota.value = data?.quota
                        } catch(e: Exception) {
                            val items = gson.fromJson<List<FileRecord>>(bodyStr, object : TypeToken<List<FileRecord>>() {}.type)
                            allFiles.value = items ?: emptyList()
                        }
                    }
                } else {
                    val error = response.errorBody()?.string() ?: "Unknown error"
                    withContext(Dispatchers.Main) { Toast.makeText(context, "Server error: $error", Toast.LENGTH_SHORT).show() }
                }
            } catch (e: Exception) { 
                Log.e("FileViewModel", "fetchFileList error: ${e.message}", e)
                val msg = e.message ?: "Unknown error"
                if (msg != "null") {
                    withContext(Dispatchers.Main) { Toast.makeText(context, "Error: $msg", Toast.LENGTH_SHORT).show() }
                }
                if (isRootMode.value) rootFiles.value = emptyList() else allFiles.value = emptyList() 
            }
            finally { isLoading.value = false }
        }
    }

    fun downloadFile(file: Any, context: Context) {
        val s = currentServer.value ?: return
        val name = when(file) { 
            is CloudItem.File -> file.record.filename ?: ""
            is CloudItem.Folder -> file.fullPath
            is FileRecord -> file.filename ?: ""
            is RootFileInfo -> file.path
            else -> return 
        }
        viewModelScope.launch { TransferService.startDownload(context, s.id, name, file is RootFileInfo || (file is CloudItem.Folder && isRootMode.value)) }
    }

    fun onFileDownloaded(name: String, uri: Uri, mime: String, context: Context) {
        val newFile = LocalFile(name, uri, mime)
        downloadedFiles.add(newFile); saveDownloadsHistory(context)
        lastDownloadedFile.value = Pair(uri, mime)
    }

    fun deleteFile(file: Any, context: Context) {
        viewModelScope.launch {
            isLoading.value = true
            try {
                val name = when(file) { 
                    is CloudItem.File -> file.record.filename ?: ""
                    is CloudItem.Folder -> file.fullPath
                    is FileRecord -> file.filename ?: ""
                    is RootFileInfo -> file.path
                    else -> return@launch 
                }
                val isRoot = file is RootFileInfo || (file is CloudItem.Folder && isRootMode.value)
                val req = createRequest(if (isRoot) "root_delete" else "delete", name)
                val res = if (isRoot) RetrofitInstance.getApi(context).rootDelete(req) 
                          else RetrofitInstance.getApi(context).deleteFile(req)
                if (res.isSuccessful) fetchFileList(context)
                else Toast.makeText(context, "Ошибка удаления: ${res.errorBody()?.string()}", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show() }
            finally { isLoading.value = false }
        }
    }

    fun deleteLocalFile(file: LocalFile, context: Context) {
        try { context.contentResolver.delete(file.uri, null, null); downloadedFiles.remove(file); saveDownloadsHistory(context) }
        catch(e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show() }
    }

    fun createFolderOnServer(name: String, context: Context) {
        viewModelScope.launch {
            isLoading.value = true
            try {
                val api = RetrofitInstance.getApi(context)
                val fullPath = if(currentPath.value == "/") "/$name" else "${currentPath.value.trimEnd('/')}/$name"
                val res = if (isRootMode.value) api.rootMkdir(createRequest("root_mkdir", fullPath)) else api.mkdir(createRequest("mkdir", fullPath))
                if (res.isSuccessful) fetchFileList(context) 
                else {
                    val error = res.errorBody()?.string() ?: "Unknown error"
                    withContext(Dispatchers.Main) { Toast.makeText(context, "Ошибка создания: $error", Toast.LENGTH_LONG).show() }
                }
            } catch (e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show() }
            finally { isLoading.value = false }
        }
    }

    fun navigateTo(folder: CloudItem.Folder, context: Context) { currentPath.value = folder.fullPath; fetchFileList(context) }
    fun navigateTo(folder: RootFileInfo, context: Context) { currentPath.value = folder.path; fetchFileList(context) }

    fun navigateBack(context: Context) {
        if (currentPath.value != "/") {
            val parts = currentPath.value.trim('/').split('/').filter { it.isNotEmpty() }
            currentPath.value = if (parts.size <= 1) "/" else "/" + parts.dropLast(1).joinToString("/")
            fetchFileList(context)
        }
    }

    fun startStatsPolling(context: Context) {
        viewModelScope.launch {
            while (true) {
                try {
                    val res = RetrofitInstance.getApi(context).getStats(createRequest("stats"))
                    if (res.isSuccessful) {
                        val body = res.body()?.string() ?: ""
                        if (body.startsWith("{")) serverStats.value = gson.fromJson(body, ServerStats::class.java)
                    }
                } catch (e: Exception) {}
                delay(5000)
            }
        }
    }

    fun openDownloadedFile(context: Context, file: LocalFile) {
        val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(file.uri, file.mimeType); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        try { context.startActivity(intent) } catch (e: Exception) { Toast.makeText(context, "Нет приложения для открытия", Toast.LENGTH_SHORT).show() }
    }

    fun runConsoleCommand(cmd: String) {
        viewModelScope.launch {
            val oldPath = currentSshPath.value
            val cleanCmd = cmd.trim()
            try {
                // Wrap command to correctly identify end of output and current path
                val combinedCmd = "cd \"$oldPath\" && { $cleanCmd ; } ; echo \"__PWD:$(pwd)\""
                val res = RetrofitInstance.getApi(null).executeSecureCommand(createRequest("exec", combinedCmd))
                
                if (res.isSuccessful) {
                    val rawOutput = res.body()?.string()?.trim() ?: ""
                    val lines = rawOutput.split('\n')
                    val pwdLine = lines.findLast { it.startsWith("__PWD:") }
                    
                    if (pwdLine != null) {
                        val newPath = pwdLine.substring(6).trim()
                        if (newPath.startsWith("/")) {
                            currentSshPath.value = newPath
                        }
                        val actualOutput = lines.filter { it != pwdLine }.joinToString("\n")
                        sshOutput.value += "$ $cleanCmd\n$actualOutput\n"
                    } else {
                        sshOutput.value += "$ $cleanCmd\n$rawOutput\n"
                    }
                } else {
                    sshOutput.value += "$ $cleanCmd\nError: ${res.errorBody()?.string() ?: "Server error"}\n"
                }
            } catch (e: Exception) { sshOutput.value += "$ $cleanCmd\nError: ${e.message}\n" }
        }
    }

    fun addMemoryUser(context: Context, user: MemoryUser) {
        viewModelScope.launch {
            try {
                val api = RetrofitInstance.getApi(context)
                val res = api.executeSecureCommand(createRequest("generate_key", user.name))
                if (res.isSuccessful) {
                    val bodyStr = res.body()?.string() ?: ""
                    if (bodyStr.trim().startsWith("{")) {
                        val data = gson.fromJson<Map<String, String>>(bodyStr, object : TypeToken<Map<String, String>>() {}.type) ?: emptyMap()
                        if (data["memory_key"] != null) {
                            memoryUsers.add(user.copy(key = data["memory_key"]))
                            context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE).edit().putString("memory_users_json", gson.toJson(memoryUsers)).apply()
                        }
                    }
                }
            } catch (e: Exception) { Log.e("FileViewModel", "addMemoryUser error: ${e.message}", e) }
        }
    }

    fun deleteMemoryUser(context: Context, user: MemoryUser) {
        viewModelScope.launch {
            try {
                memoryUsers.remove(user)
                context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE).edit().putString("memory_users_json", gson.toJson(memoryUsers)).apply()
            } catch (e: Exception) { Log.e("FileViewModel", "Error deleting user", e) }
        }
    }

    fun deleteUserViaSsh(context: Context, user: MemoryUser, onProgress: (String) -> Unit) {
        deleteUserViaSsh(context, user.key ?: "", onProgress)
        deleteMemoryUser(context, user)
    }

    fun deleteUserViaSsh(context: Context, keyId: String, onProgress: (String) -> Unit) {
        val s = currentServer.value ?: return
        if (keyId.isBlank()) return
        viewModelScope.launch {
            val success = sshManager.deleteUserViaSsh(s.ip, s.user, s.auth, keyId, onProgress)
            if (success) {
                withContext(Dispatchers.Main) { 
                    Toast.makeText(context, "Пользователь удален через SSH", Toast.LENGTH_SHORT).show() 
                }
            } else {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Ошибка удаления через SSH", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun fetchPickerFolders(context: Context, path: String) {
        val s = currentServer.value ?: return
        pickerPath.value = path
        viewModelScope.launch {
            pickerLoading.value = true
            try {
                val api = RetrofitInstance.getApi(context)
                val response = api.rootList(createRequest("root_list", path))
                if (response.isSuccessful) {
                    val bodyStr = response.body()?.string() ?: "[]"
                    if (bodyStr.startsWith("[")) {
                        val list: List<RootFileInfo>? = gson.fromJson(bodyStr, object : TypeToken<List<RootFileInfo>>() {}.type)
                        pickerFolders.clear(); pickerFolders.addAll((list ?: emptyList()).filter { it.is_dir }.sortedBy { it.name.lowercase() })
                    }
                }
            } catch (e: Exception) { Log.e("FileViewModel", "fetchPickerFolders error: ${e.message}", e) }
            finally { pickerLoading.value = false }
        }
    }

    fun loadThumbnail(path: String, context: Context) {
        if (thumbnailCache.containsKey(path) || loadingThumbs.contains(path)) return
        loadingThumbs.add(path)
        viewModelScope.launch(Dispatchers.IO) {
            delay(100)
            try {
                val response = RetrofitInstance.getApi(context).getThumbnail(createRequest("thumb", path))
                if (response.isSuccessful) {
                    val bytes = response.body()?.bytes()
                    if (bytes != null) {
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        withContext(Dispatchers.Main) {
                            thumbnailCache[path] = bitmap
                        }
                    }
                }
            } catch (e: Exception) { Log.e("FileViewModel", "loadThumbnail error: $path", e) }
            finally { loadingThumbs.remove(path) }
        }
    }
    
    fun deleteServerFromList(server: ServerConfig, context: Context) { serverList.remove(server); saveServers(context) }
    
    fun saveServers(context: Context) { 
        val prefs = context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("server_list_json", gson.toJson(serverList)).apply()
        RetrofitInstance.clearCache()
        if (currentServer.value == null) currentServer.value = serverList.firstOrNull()
        isSetupMode.value = serverList.isEmpty() 
    }

    fun addOrUpdateServer(updatedServer: ServerConfig, context: Context) {
        val existingIdx = serverList.indexOfFirst { it.id == updatedServer.id }
        if (existingIdx != -1) {
            serverList[existingIdx] = updatedServer
        } else {
            serverList.add(updatedServer)
        }
        saveServers(context)
    }

    fun syncConfigFromSsh(server: ServerConfig, context: Context) { viewModelScope.launch { val config = sshManager.fetchRemoteConfig(server.ip, server.user, server.auth) ?: return@launch; val idx = serverList.indexOfFirst { it.id == server.id }; if (idx != -1) { serverList[idx] = serverList[idx].copy(apiToken = config.apiToken ?: serverList[idx].apiToken); if (currentServer.value?.id == server.id) { currentServer.value = serverList[idx]; RetrofitInstance.clearCache() }; saveServers(context); withContext(Dispatchers.Main) { Toast.makeText(context, "Синхронизировано", Toast.LENGTH_SHORT).show() } } } }
    fun serviceAction(server: ServerConfig, action: String, context: Context, onProgress: (String) -> Unit) { viewModelScope.launch { if (sshManager.serviceAction(server.ip, server.user, server.auth, action, onProgress)) { if (action == "delete") { serverList.remove(server); saveServers(context); currentServer.value = serverList.firstOrNull() } } } }
    
    fun setupVps(server: ServerConfig, context: Context, onProgress: (String) -> Unit) { 
        viewModelScope.launch { 
            val apiToken = if (server.apiToken.isBlank()) CryptoUtils.generateRandomKey(32) else server.apiToken
            val updatedServer = server.copy(apiToken = apiToken)

            if (sshManager.setupServer(updatedServer.ip, updatedServer.user, updatedServer.auth, updatedServer.apiToken, updatedServer.port.toString(), null, null, null, onProgress)) { 
                addOrUpdateServer(updatedServer, context)
                withContext(Dispatchers.Main) { selectServer(updatedServer, context) } 
            } 
        } 
    }
    
    fun updateSoftwareCustom(server: ServerConfig, uri: Uri, context: Context, onProgress: (String) -> Unit) { viewModelScope.launch { onProgress("Starting local update...") } }
    fun setLanguage(context: Context, lang: String) { appLanguage.value = lang; context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE).edit().putString("language", lang).apply() }
    fun toggleThumbnails(context: Context) { showThumbnails.value = !showThumbnails.value; context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE).edit().putBoolean("show_thumbnails", showThumbnails.value).apply() }
    fun toggleTheme(context: Context) { isDarkTheme.value = !isDarkTheme.value; context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE).edit().putBoolean("dark_theme", isDarkTheme.value).apply() }
    fun saveDownloadsHistory(context: Context) { val data = downloadedFiles.map { mapOf("name" to it.name, "uri" to it.uri.toString(), "mime" to it.mimeType) }; context.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE).edit().putString("downloaded_files_json", gson.toJson(data)).apply() }
}
