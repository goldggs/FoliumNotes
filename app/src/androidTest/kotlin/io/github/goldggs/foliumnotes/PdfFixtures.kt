package io.github.goldggs.foliumnotes

import android.content.Context
import java.io.File

/** Copies a PDF fixture from the test assets into [directory] and returns the copy. */
fun copyFixture(
    context: Context,
    name: String,
    directory: File,
): File {
    directory.mkdirs()
    val target = File(directory, name)
    context.assets.open("pdf/$name").use { input -> target.outputStream().use { input.copyTo(it) } }
    return target
}

/** The bytes of a PDF fixture as shipped. */
fun fixtureBytes(
    context: Context,
    name: String,
): ByteArray = context.assets.open("pdf/$name").use { it.readBytes() }
