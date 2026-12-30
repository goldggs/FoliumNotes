package io.github.ianthella.foliumnotes.core.update

/**
 * Compares the installed signing certificate with the release certificate embedded at build time.
 * Digests are compared without case or separators, so "AB:CD" and "abcd" are the same digest.
 * Pure, so both paths are unit tested.
 */
public fun checkSignature(
    debugBuild: Boolean,
    expectedSha256: String,
    installedSha256: String?,
): SignatureStatus {
    if (debugBuild) return SignatureStatus.Skipped
    val expected = normalizeDigest(expectedSha256)
    if (expected.isEmpty()) return SignatureStatus.NotChecked
    val installed = installedSha256?.let { normalizeDigest(it) }?.takeIf { it.isNotEmpty() }
    return when {
        installed == null -> SignatureStatus.Unknown
        installed == expected -> SignatureStatus.Match
        else -> SignatureStatus.Mismatch
    }
}

/** Lowercase hex digits only. Colons, spaces, and any other character are dropped. */
public fun normalizeDigest(digest: String): String =
    digest.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }.lowercase()
