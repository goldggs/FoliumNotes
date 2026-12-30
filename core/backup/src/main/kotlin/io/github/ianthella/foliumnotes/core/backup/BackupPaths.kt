package io.github.ianthella.foliumnotes.core.backup

import java.security.MessageDigest

/**
 * True when [name] is a relative path with no empty, `.` or `..` segments, no backslash, and no drive or colon. An
 * archive entry that fails this check is a zip slip attempt.
 */
internal fun isSafeEntryName(name: String): Boolean {
    if (name.isEmpty() || name.startsWith("/")) return false
    if (name.contains('\\') || name.contains(':')) return false
    return name.split('/').none { it.isEmpty() || it == "." || it == ".." }
}

internal fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { byte -> "%02x".format(byte) }
