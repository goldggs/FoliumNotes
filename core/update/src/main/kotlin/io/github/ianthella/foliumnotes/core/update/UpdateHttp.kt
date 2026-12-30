package io.github.ianthella.foliumnotes.core.update

import java.io.File

/**
 * Network access for the update check. The app uses [HttpUrlConnectionUpdateHttp]; tests use a fake, so unit tests
 * never touch the network.
 */
public interface UpdateHttp {
    /** Returns the body of [url] as text. Throws [java.io.IOException] on any failure, including an oversized body. */
    public suspend fun fetchText(url: String): String

    /**
     * Writes the body of [url] to [target]. Throws [java.io.IOException] on failure or when the body is larger than
     * [maxBytes]. A partial file is never left at [target].
     */
    public suspend fun fetchFile(
        url: String,
        target: File,
        maxBytes: Long,
    )
}
