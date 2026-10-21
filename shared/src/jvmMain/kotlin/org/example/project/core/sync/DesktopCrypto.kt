package org.example.project.core.sync

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64

private val secureRandom = SecureRandom()

actual fun newLanSecret(): String {
    val bytes = ByteArray(16).also(secureRandom::nextBytes)
    val symbols = "0123456789abcdef"
    return buildString {
        for (b in bytes) {
            val n = b.toInt() and 255
            append(symbols[n shr 4])
            append(symbols[n and 15])
        }
    }
}

private fun parseSecret(secret: String): ByteArray {
    require(secret.length == 32 && secret.all { it in "0123456789abcdefABCDEF" }) {
        "Kod parowania musi zawierać 32 znaki szesnastkowe"
    }
    return ByteArray(16) { index ->
        secret.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
}

actual fun encryptLanPayload(plain: String, secret: String): String {
    val nonce = ByteArray(12).also(secureRandom::nextBytes)
    val key = SecretKeySpec(parseSecret(secret), "AES")
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
    val sealed = cipher.doFinal(plain.encodeToByteArray())
    return Base64.Default.encode(nonce + sealed)
}

actual fun decryptLanPayload(encoded: String, secret: String): String {
    require(encoded.length < 5_000_000) { "Pakiet przekracza limit" }
    val all = Base64.Default.decode(encoded)
    require(all.size >= 29) { "Niepoprawny pakiet" }
    val key = SecretKeySpec(parseSecret(secret), "AES")
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, all.copyOfRange(0, 12)))
    return cipher.doFinal(all.copyOfRange(12, all.size)).decodeToString()
}
