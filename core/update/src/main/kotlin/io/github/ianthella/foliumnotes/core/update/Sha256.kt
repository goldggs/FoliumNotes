package io.github.ianthella.foliumnotes.core.update

import java.io.File
import java.security.MessageDigest

private const val BUFFER_BYTES = 8192
private const val BYTE_MASK = 0xff
private const val HEX_RADIX = 16

/** Lowercase hex SHA-256 of [bytes]. */
public fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

/** Lowercase hex SHA-256 of [file], read in pieces so a large APK is not held in memory. */
public fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(BUFFER_BYTES)
    file.inputStream().use { input ->
        var read = input.read(buffer)
        while (read >= 0) {
            digest.update(buffer, 0, read)
            read = input.read(buffer)
        }
    }
    return digest.digest().toHex()
}

private fun ByteArray.toHex(): String =
    joinToString("") { (it.toInt() and BYTE_MASK).toString(HEX_RADIX).padStart(2, '0') }
