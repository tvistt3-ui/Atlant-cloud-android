package com.example.cloudf

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class ProgressRequestBody(
    private val contentType: MediaType?,
    private val contentResolver: ContentResolver,
    private val uri: Uri,
    private val key: String,
    private val iv: ByteArray?,
    private val onProgress: (Float) -> Unit
) : RequestBody() {

    private var fileSize = -1L

    override fun contentType(): MediaType? = contentType

    override fun contentLength(): Long {
        if (fileSize == -1L) {
            try {
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIndex != -1) {
                            fileSize = cursor.getLong(sizeIndex)
                        }
                    }
                }
            } catch (e: Exception) {
                fileSize = -1L
            }
        }
        return fileSize
    }

    @Throws(IOException::class)
    override fun writeTo(sink: BufferedSink) {
        val fileLength = contentLength()
        val inputStream = contentResolver.openInputStream(uri)
            ?: throw IOException("Could not open stream for URI: $uri")

        inputStream.use { input ->
            var uploaded: Long = 0
            val buffer = ByteArray(65536) // Ускоренный буфер 64KB
            var read: Int

            if (iv != null && key.isNotEmpty()) {
                val cipher = Cipher.getInstance("AES/CTR/NoPadding")
                val keyBytes = key.toByteArray(Charsets.UTF_8).let { 
                    if (it.size >= 32) it.copyOf(32) else it.copyOf(32) 
                }
                cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))

                while (input.read(buffer).also { read = it } != -1) {
                    val encrypted = cipher.update(buffer, 0, read)
                    if (encrypted != null) {
                        sink.write(encrypted)
                    }
                    uploaded += read
                    if (fileLength > 0) onProgress(uploaded.toFloat() / fileLength)
                }
                val final = cipher.doFinal()
                if (final != null) {
                    sink.write(final)
                }
            } else {
                while (input.read(buffer).also { read = it } != -1) {
                    sink.write(buffer, 0, read)
                    uploaded += read
                    if (fileLength > 0) onProgress(uploaded.toFloat() / fileLength)
                }
            }
            sink.flush()
        }
    }
}
