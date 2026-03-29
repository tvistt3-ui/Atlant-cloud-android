package com.example.cloudf

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoUtils {
    fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    fun String.hexToBytes(): ByteArray = try {
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    } catch (e: Exception) {
        byteArrayOf()
    }

    fun String.to32Bytes(): ByteArray {
        val bytes = this.toByteArray(Charsets.UTF_8)
        val fixed = ByteArray(32)
        System.arraycopy(bytes, 0, fixed, 0, Math.min(bytes.size, 32))
        return fixed
    }

    fun String.toKeyId(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(this.toByteArray(Charsets.UTF_8))
        return hash.toHex().take(16)
    }

    fun encrypt(data: ByteArray, keyBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val iv = generateRandomIv()
        val cipher = getCipher(Cipher.ENCRYPT_MODE, keyBytes, iv)
        return cipher.doFinal(data) to iv
    }

    fun decrypt(data: ByteArray, keyBytes: ByteArray, ivBytes: ByteArray): ByteArray {
        val cipher = getCipher(Cipher.DECRYPT_MODE, keyBytes, ivBytes)
        return cipher.doFinal(data)
    }

    fun getCipher(mode: Int, keyBytes: ByteArray, ivBytes: ByteArray): Cipher {
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(mode, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
        return cipher
    }
    
    fun generateRandomIv(): ByteArray = ByteArray(16).apply { SecureRandom().nextBytes(this) }
    
    fun generateRandomKey(length: Int = 32): String {
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..length).map { chars.random() }.joinToString("")
    }
}
