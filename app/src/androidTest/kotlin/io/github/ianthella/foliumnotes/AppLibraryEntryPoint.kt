package io.github.ianthella.foliumnotes

import android.content.Context
import android.net.Uri
import dagger.hilt.android.EntryPointAccessors
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.data.LibraryRepository
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Imports a PDF fixture through the app's own repository. A second repository over the same files would write the
 * index on disk while the running app keeps its own copy, so the library screen would not show the note.
 */
internal fun importFixtureIntoAppLibrary(
    context: Context,
    name: String,
): Outcome<Note> {
    val fixture = copyFixture(name, File(context.cacheDir, "import-${System.nanoTime()}"))
    val repository =
        EntryPointAccessors
            .fromApplication(context.applicationContext, LibraryTestAccess::class.java)
            .libraryRepository()
    return runBlocking { repository.importPdf(null, Uri.fromFile(fixture)) }
}

/** Removes one note from the app library, so later tests see the same list they saw before. */
internal fun removeAppLibraryNote(
    context: Context,
    id: NodeId,
) {
    val repository = appLibraryRepository(context)
    runBlocking { repository.deleteNote(id) }
}

/** Removes every root note whose title starts with [prefix] from the app library. */
internal fun removeAppLibraryNotes(
    context: Context,
    prefix: String,
) {
    val repository = appLibraryRepository(context)
    runBlocking {
        val root = repository.contents(null)
        if (root is Outcome.Success) {
            root.value.notes
                .filter { it.title.startsWith(prefix) }
                .forEach { repository.deleteNote(it.id) }
        }
    }
}

private fun appLibraryRepository(context: Context): LibraryRepository =
    EntryPointAccessors
        .fromApplication(context.applicationContext, LibraryTestAccess::class.java)
        .libraryRepository()
