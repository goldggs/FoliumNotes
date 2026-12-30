package io.github.ianthella.foliumnotes.core.update

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 20_000
private const val TEXT_LIMIT_BYTES = 64L * 1024
private const val BUFFER_BYTES = 8192
private const val PARTIAL_SUFFIX = ".part"

/**
 * [UpdateHttp] on HttpURLConnection. Only the fixed release URLs are used. The platform follows GitHub's redirects.
 */
public class HttpUrlConnectionUpdateHttp
    @Inject
    constructor() : UpdateHttp {
        override suspend fun fetchText(url: String): String =
            withContext(Dispatchers.IO) {
                withBody(url) { input -> String(readLimited(input, TEXT_LIMIT_BYTES), Charsets.UTF_8) }
            }

        override suspend fun fetchFile(
            url: String,
            target: File,
            maxBytes: Long,
        ) {
            withContext(Dispatchers.IO) {
                target.parentFile?.mkdirs()
                val partial = File(target.path + PARTIAL_SUFFIX)
                try {
                    withBody(url) { input ->
                        FileOutputStream(partial).use { output -> copyLimited(input, output, maxBytes) }
                    }
                    target.delete()
                    check(partial.renameTo(target)) { "The download could not be saved" }
                } finally {
                    partial.delete()
                }
            }
        }
    }

/** Opens [url] with GET, requires HTTP 200, and runs [block] on the body. The connection is always closed. */
private inline fun <T> withBody(
    url: String,
    block: (InputStream) -> T,
): T {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.requestMethod = "GET"
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code")
        return connection.inputStream.use(block)
    } finally {
        connection.disconnect()
    }
}

private fun readLimited(
    input: InputStream,
    limit: Long,
): ByteArray {
    val output = ByteArrayOutputStream()
    copyLimited(input, output, limit)
    return output.toByteArray()
}

private fun copyLimited(
    input: InputStream,
    output: OutputStream,
    limit: Long,
) {
    val buffer = ByteArray(BUFFER_BYTES)
    var total = 0L
    var read = input.read(buffer)
    while (read >= 0) {
        total += read
        if (total > limit) throw IOException("The download is larger than expected")
        output.write(buffer, 0, read)
        read = input.read(buffer)
    }
}
