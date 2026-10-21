package org.example.project.core.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.example.project.core.media.AndroidLibraryMediaContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.io.encoding.Base64

private const val KEY_ALIAS = "biblioteka_lan_trusted_v1"
private val storageLock = Any()
private fun prefs() = AndroidLibraryMediaContext.app.getSharedPreferences(
    "biblioteka_trusted_lan", Context.MODE_PRIVATE
)

private fun keystoreKey(): SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore")
    store.load(null)
    (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    generator.init(KeyGenParameterSpec.Builder(
        KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256).build())
    return generator.generateKey()
}

actual fun loadTrustedLanState(): TrustedLanState = synchronized(storageLock) {
    val saved = prefs().getString("data", null) ?: return@synchronized TrustedLanState()
    val binary = Base64.Default.decode(saved)
    require(binary.size > 12) { "Nie można odczytać sparowanych urządzeń" }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, keystoreKey(),
        GCMParameterSpec(128, binary.copyOfRange(0, 12)))
    decodeTrustedLanState(
        cipher.doFinal(binary.copyOfRange(12, binary.size)).decodeToString()
    )
}

actual fun saveTrustedLanState(value: TrustedLanState) = synchronized(storageLock) {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
    val bytes = cipher.iv + cipher.doFinal(encodeTrustedLanState(value).encodeToByteArray())
    check(prefs().edit().putString("data", Base64.Default.encode(bytes)).commit()) {
        "Nie udało się zapisać klucza sparowanego urządzenia"
    }
}
