package com.example.cloudf

import android.net.Uri

enum class AppMode {
    STORAGE, SYSTEM, TERMINAL, DOWNLOADS, SERVERS, SETTINGS, USER_MANAGEMENT
}

data class ServerConfig(
    var id: String,
    var name: String,
    var ip: String,
    var port: Int = 8443,
    var user: String,
    var auth: String,
    var apiToken: String,      // Admin key (полный ключ, не masterKey)
    var memoryKey: String? = null  // User memory key
)

sealed class CloudItem {
    data class Folder(val name: String, val fullPath: String) : CloudItem()
    data class File(val record: FileRecord) : CloudItem()
}

data class LocalFile(val name: String, val uri: Uri, val mimeType: String)

data class MemoryUser(val name: String, val quotaGb: Double, val key: String? = null)

data class FileRecord(
    val id: Int = 0,
    val filename: String?,
    val size: Long,
    val created: String,
    val is_dir: Boolean = false,
    val name: String? = null,
    val owner_key: String? = null,
    val thumbnail: String? = null
)

data class FileListResponse(
    val files: List<FileRecord> = emptyList(),
    val quota: UserQuotaInfo? = null
)

data class UserQuotaInfo(
    val memory_key: String,
    val used_bytes: Long,
    val quota_bytes: Long,
    val can_upload: Boolean,
    val remaining_bytes: Long
)

data class RootFileInfo(
    val name: String,
    val is_dir: Boolean,
    val size: Long,
    val path: String
)

data class ServerStats(
    val cpu_usage: String,
    val mem_total: String,
    val mem_free: String,
    val disk_total: String?,
    val disk_used: String?,
    val disk_free: String,
    val uptime: String?,
    val os: String
)

data class EncryptedRequestWrapper(
    val command: String,
    val param: String = "",
    val nonce: String = java.util.UUID.randomUUID().toString()
)
