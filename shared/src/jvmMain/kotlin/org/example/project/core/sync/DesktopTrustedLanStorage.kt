package org.example.project.core.sync

import com.sun.jna.platform.win32.Crypt32Util
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.security.SecureRandom
import kotlin.io.encoding.Base64

private val storageLock = Any()
private val windows = System.getProperty("os.name").startsWith("Windows", true)
private fun storageDir(): File {
    val root = System.getProperty("biblioteka.lan.pairing.dir")?.let(::File)
        ?: if (windows) File(
            System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "Biblioteka"
        ) else File(System.getProperty("user.home"), ".biblioteka")
    require(root.isDirectory || root.mkdirs()) { "Nie można zapisać danych parowania" }
    privatePermissions(root)
    return root
}
private fun privatePermissions(file: File) {
    if (windows) return // DPAPI binds ciphertext to the logged-in Windows user.
    runCatching {
        Files.setPosixFilePermissions(file.toPath(), if (file.isDirectory) setOf(
            PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE
        ) else setOf(
            PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE
        ))
    }
}
private fun localTestKey(root: File): String {
    val keyFile = File(root, "lan-dev-key")
    if (keyFile.exists()) return keyFile.readText().trim()
    val key = newLanSecret()
    keyFile.writeText(key)
    privatePermissions(keyFile)
    return key
}
private fun seal(plain: String, dir: File): ByteArray = if (windows) {
    Crypt32Util.cryptProtectData(plain.encodeToByteArray())
} else {
    encryptLanPayload(plain, localTestKey(dir)).encodeToByteArray()
}
private fun open(ciphertext: ByteArray, dir: File): String = if (windows) {
    Crypt32Util.cryptUnprotectData(ciphertext).decodeToString()
} else {
    decryptLanPayload(ciphertext.decodeToString(), localTestKey(dir))
}

actual fun loadTrustedLanState(): TrustedLanState = synchronized(storageLock) {
    val dir = storageDir()
    val data = File(dir, "lan-pairs.dat")
    if (!data.exists()) return@synchronized TrustedLanState()
    decodeTrustedLanState(open(data.readBytes(), dir))
}

actual fun saveTrustedLanState(value: TrustedLanState) = synchronized(storageLock) {
    val dir = storageDir()
    val target = File(dir, "lan-pairs.dat")
    val temp = File.createTempFile("lan-", ".tmp", dir)
    try {
        privatePermissions(temp)
        temp.writeBytes(seal(encodeTrustedLanState(value), dir))
        if (!temp.renameTo(target)) {
            // Windows cannot atomically rename over an existing destination.
            java.nio.file.Files.move(
                temp.toPath(), target.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
        }
        privatePermissions(target)
    } finally {
        temp.delete()
    }
}
