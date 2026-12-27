package io.github.goldggs.foliumnotes.core.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.common.SystemTimeSource
import io.github.goldggs.foliumnotes.core.model.DeleteSummary
import io.github.goldggs.foliumnotes.core.model.Folder
import io.github.goldggs.foliumnotes.core.model.FolderContents
import io.github.goldggs.foliumnotes.core.model.NodeId
import io.github.goldggs.foliumnotes.core.model.Note
import io.github.goldggs.foliumnotes.core.model.SearchResults
import io.github.goldggs.foliumnotes.core.model.SearchScope
import io.github.goldggs.foliumnotes.core.storage.LibraryStore
import io.github.goldggs.foliumnotes.core.storage.RoomLibraryIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Library backed by the app's private files directory, with a Room index beside it (spec 7.4). All file and
 * index work runs on the IO dispatcher.
 *
 * Production code gets one shared instance from Hilt, so the index database is opened once per process.
 */
@Suppress("TooManyFunctions") // One pass-through per repository method (D41).
@Singleton
public class FileLibraryRepository private constructor(
    private val store: LibraryStore,
) : LibraryRepository {
    /** Production constructor: the library under the app's files folder, indexed in the app's databases folder. */
    @Inject
    public constructor(
        @ApplicationContext context: Context,
    ) : this(
        LibraryStore(
            root = File(context.filesDir, LIBRARY_DIR),
            time = SystemTimeSource,
            index = RoomLibraryIndex(context),
        ),
    )

    /**
     * Test seam: a repository over an explicit library folder and index database. Tests use this so that each
     * test owns its data. Production code uses the Hilt constructor.
     */
    public constructor(
        context: Context,
        root: File,
        indexDatabaseName: String,
    ) : this(
        LibraryStore(
            root = root,
            time = SystemTimeSource,
            index = RoomLibraryIndex(context, indexDatabaseName),
        ),
    )

    override suspend fun contents(folderId: NodeId?): Outcome<FolderContents> = onIo { store.contents(folderId) }

    override suspend fun search(
        query: String,
        scope: SearchScope,
    ): Outcome<SearchResults> = onIo { store.search(query, scope) }

    override suspend fun allFolders(): Outcome<List<Folder>> = onIo { store.allFolders() }

    override suspend fun createFolder(
        parentId: NodeId?,
        name: String,
    ): Outcome<Folder> = onIo { store.createFolder(parentId, name) }

    override suspend fun renameFolder(
        id: NodeId,
        name: String,
    ): Outcome<Folder> = onIo { store.renameFolder(id, name) }

    override suspend fun moveFolder(
        id: NodeId,
        parentId: NodeId?,
    ): Outcome<Folder> = onIo { store.moveFolder(id, parentId) }

    override suspend fun describeFolderDeletion(id: NodeId): Outcome<DeleteSummary> =
        onIo { store.describeFolderDeletion(id) }

    override suspend fun deleteFolder(id: NodeId): Outcome<DeleteSummary> = onIo { store.deleteFolder(id) }

    override suspend fun createNote(
        folderId: NodeId?,
        title: String,
    ): Outcome<Note> = onIo { store.createNote(folderId, title) }

    override suspend fun renameNote(
        id: NodeId,
        title: String,
    ): Outcome<Note> = onIo { store.renameNote(id, title) }

    override suspend fun moveNote(
        id: NodeId,
        folderId: NodeId?,
    ): Outcome<Note> = onIo { store.moveNote(id, folderId) }

    override suspend fun duplicateNote(id: NodeId): Outcome<Note> = onIo { store.duplicateNote(id) }

    override suspend fun deleteNote(id: NodeId): Outcome<Unit> = onIo { store.deleteNote(id) }

    override suspend fun note(id: NodeId): Outcome<Note> = onIo { store.note(id) }

    private suspend fun <T> onIo(block: () -> Outcome<T>): Outcome<T> = withContext(Dispatchers.IO) { block() }

    private companion object {
        const val LIBRARY_DIR = "library"
    }
}
