package io.github.ianthella.foliumnotes.core.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Release metadata published next to the APK as version.json (spec 8). */
@Serializable
public data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkSha256: String,
    val minSdk: Int,
    val releasedAt: String,
)

private const val SHA256_HEX_LENGTH = 64
private val json = Json { ignoreUnknownKeys = true }

/**
 * Reads version.json. Returns null when the text is not a valid manifest: a missing field, a wrong type, a version
 * code below 1, or a checksum that is not 64 hex digits. The checksum is returned in lowercase.
 */
public fun parseUpdateManifest(text: String): UpdateManifest? {
    val decoded = runCatching { json.decodeFromString(UpdateManifest.serializer(), text) }.getOrNull() ?: return null
    val hash = decoded.apkSha256.lowercase()
    val valid = decoded.versionCode >= 1 && hash.length == SHA256_HEX_LENGTH && hash.all(::isHexDigit)
    return if (valid) decoded.copy(apkSha256 = hash) else null
}

private fun isHexDigit(char: Char): Boolean = char in '0'..'9' || char in 'a'..'f'
