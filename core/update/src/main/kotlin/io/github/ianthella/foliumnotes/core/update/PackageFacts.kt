package io.github.ianthella.foliumnotes.core.update

/**
 * A build's version code and the SHA-256 of its first signing certificate. The certificate is null when it cannot be
 * read.
 */
public data class PackageFacts(
    val versionCode: Int,
    val signerSha256: String?,
)
