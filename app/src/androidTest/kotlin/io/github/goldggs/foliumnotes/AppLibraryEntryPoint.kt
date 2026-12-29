package io.github.goldggs.foliumnotes

import android.content.Context
import android.net.Uri
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.LibraryRepository
import io.github.goldggs.foliumnotes.core.model.Note
import kotlinx.coroutines.runBlocking
import java.io.File

/** Reaches the running app's own library repository, the one the library screen reads from. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface AppLibraryEntryPoint {
    fun libraryRepository(): LibraryRepository
}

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
            .fromApplication(context.applicationContext, AppLibraryEntryPoint::class.java)
            .libraryRepository()
    return runBlocking { repository.importPdf(null, Uri.fromFile(fixture)) }
}
