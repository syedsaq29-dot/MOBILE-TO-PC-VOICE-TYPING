package com.example.data.protocol

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val nonceBase64: String,
    val ciphertextBase64: String
)

object CryptoEngine {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private val secureRandom = SecureRandom()

    fun generateKeyBase64(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun encrypt(plaintext: String, base64Key: String): EncryptedPayload {
        val keyBytes = Base64.decode(base64Key, Base64.DEFAULT)
        require(keyBytes.size == 32) { "AES-256 key must be 32 bytes, got ${keyBytes.size}" }

        val nonce = ByteArray(NONCE_BYTES)
        secureRandom.nextBytes(nonce)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val spec = GCMParameterSpec(TAG_BITS, nonce)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec)

        val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedPayload(
            nonceBase64 = Base64.encodeToString(nonce, Base64.NO_WRAP),
            ciphertextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        )
    }

    fun decrypt(nonceBase64: String, ciphertextBase64: String, base64Key: String): String {
        val keyBytes = Base64.decode(base64Key, Base64.DEFAULT)
        require(keyBytes.size == 32) { "AES-256 key must be 32 bytes, got ${keyBytes.size}" }

        val nonce = Base64.decode(nonceBase64, Base64.DEFAULT)
        val cipherBytes = Base64.decode(ciphertextBase64, Base64.DEFAULT)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val spec = GCMParameterSpec(TAG_BITS, nonce)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }
}
