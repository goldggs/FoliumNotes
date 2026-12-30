package io.github.ianthella.foliumnotes

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/**
 * Copies a PDF fixture from the test APK's assets into [directory] and returns the copy. The fixtures ship with the
 * test APK, so they are read through the instrumentation context, not the app context.
 */
fun copyFixture(
    name: String,
    directory: File,
): File {
    directory.mkdirs()
    val target = File(directory, name)
    fixtureBytesOf(name).inputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
    return target
}

/** The bytes of a PDF fixture as shipped. */
fun fixtureBytes(name: String): ByteArray = fixtureBytesOf(name)

private fun fixtureBytesOf(name: String): ByteArray =
    InstrumentationRegistry
        .getInstrumentation()
        .context.assets
        .open("pdf/$name")
        .use { it.readBytes() }
