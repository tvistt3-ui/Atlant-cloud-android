package com.example.cloudf

import com.example.cloudf.CryptoUtils.hexToBytes
import com.example.cloudf.CryptoUtils.toHex
import com.example.cloudf.CryptoUtils.toKeyId
import com.example.cloudf.CryptoUtils.to32Bytes
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Interceptor for secure communication with the server.
 *
 * Server auth model (new):
 * - No masterKey. Every user has a unique memoryKey.
 * - Admin users authenticate with apiToken (their admin memoryKey/key).
 * - Header X-Auth-Key-ID = keyToID(userKey) — SHA256 first 16 hex chars.
 * - Body encrypted with AES-CTR using the user's key (32 bytes padded).
 * - Response decrypted with the same user key.
 */
class SecureNetworkInterceptor(private val config: ServerConfig?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        // Determine the effective key: admin uses apiToken, user uses memoryKey
        val effectiveKey = when {
            config == null -> return chain.proceed(originalRequest)
            !config.apiToken.isNullOrBlank() -> config.apiToken
            !config.memoryKey.isNullOrBlank() -> config.memoryKey!!
            else -> return chain.proceed(originalRequest)
        }

        val effectiveKeyBytes = effectiveKey.to32Bytes()
        val keyId = effectiveKey.toKeyId()

        val builder = originalRequest.newBuilder()
        // Auth via Key ID header (server maps keyId -> memoryKey)
        builder.header("X-Auth-Key-ID", keyId)

        var request = builder.build()

        // Encrypt JSON body for POST requests (except /upload which handles its own encryption)
        val path = originalRequest.url.encodedPath
        if (request.method == "POST" &&
            request.body?.contentType()?.subtype?.contains("json") == true &&
            path != "/upload"
        ) {
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val (encryptedBody, iv) = CryptoUtils.encrypt(buffer.readByteArray(), effectiveKeyBytes)
            request = request.newBuilder()
                .header("X-Encryption-IV", iv.toHex())
                .method(request.method, encryptedBody.toRequestBody(request.body?.contentType()))
                .build()
        }

        val response = chain.proceed(request)
        val ivHex = response.header("X-Encryption-IV") ?: return response

        val body = response.body ?: return response
        val contentType = body.contentType()
        val encryptedBytes = body.bytes()
        if (encryptedBytes.isEmpty()) {
            return response.newBuilder().body(encryptedBytes.toResponseBody(contentType)).build()
        }

        return try {
            val decrypted = CryptoUtils.decrypt(encryptedBytes, effectiveKeyBytes, ivHex.hexToBytes())
            response.newBuilder().body(decrypted.toResponseBody(contentType)).build()
        } catch (e: Exception) {
            response.newBuilder().body(encryptedBytes.toResponseBody(contentType)).build()
        }
    }
}
