package com.example.cloudf

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

fun String.hexToBytes(): ByteArray = try { 
    chunked(2).map { it.toInt(16).toByte() }.toByteArray() 
} catch (e: Exception) { 
    byteArrayOf() 
}

fun Uri.getMimeType(context: Context): String {
    return context.contentResolver.getType(this) ?: "application/octet-stream"
}
