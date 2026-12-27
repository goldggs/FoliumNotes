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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Library backed by the app's private files directory. All file work runs on the IO dispatcher. */
@Suppress("TooManyFunctions") // One pass-through per repository method (D41).
public class FileLibraryRepository
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : LibraryRepository {
        private val store = LibraryStore(File(context.filesDir, LIBRARY_DIR), SystemTimeSource)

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

        private suspend fun <T> onIo(block: () -> Outcome<T>): Outcome<T> = withContext(Dispatchers.IO) { block() }

        private companion object {
            const val LIBRARY_DIR = "library"
        }
    }
