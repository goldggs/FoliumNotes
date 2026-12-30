package io.github.ianthella.foliumnotes.core.backup

import kotlinx.serialization.Serializable

/**
 * Constants of the `.fnbackup` format (spec 7.3). The format version is part of the file and never changes meaning.
 */
public object BackupFormat {
    public const val FORMAT: String = "foliumnotes-backup"
    public const val VERSION: Int = 1
    public const val MANIFEST_NAME: String = "backup.json"
}

/** Size and count limits applied while reading a backup. The app uses [DEFAULT]. */
public data class BackupLimits(
    val maxEntryBytes: Long,
    val maxTotalBytes: Long,
    val maxEntries: Int,
) {
    /** Companion holding the default limits. */
    public companion object {
        /** 64 MiB per entry, 512 MiB in total, 20,000 entries. */
        public val DEFAULT: BackupLimits =
            BackupLimits(maxEntryBytes = 64L * 1024 * 1024, maxTotalBytes = 512L * 1024 * 1024, maxEntries = 20_000)
    }
}

/** Why a backup was refused. Each reason has one plain sentence in the app. */
public enum class BackupProblem {
    NOT_A_BACKUP,
    ZIP_SLIP,
    TOO_LARGE,
    TOO_MANY_ENTRIES,
    MANIFEST_MISSING,
    MANIFEST_INVALID,
    UNSUPPORTED_VERSION,
    FILE_SET_MISMATCH,
    HASH_MISMATCH,
    NOT_A_LIBRARY,
}

/**
 * The `backup.json` entry. Every file in the archive, except the manifest itself, is listed with its size and SHA-256.
 */
@Serializable
public data class BackupManifest(
    val format: String,
    val version: Int,
    val appVersion: String,
    val createdAt: String,
    val entries: List<ManifestEntry>,
)

/** One payload file in the manifest: its path inside the archive, byte size, and SHA-256 in lowercase hex. */
@Serializable
public data class ManifestEntry(
    val path: String,
    val size: Long,
    val sha256: String,
)
