package io.github.ianthella.foliumnotes.core.storage

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
import java.io.IOException
import java.util.Locale

/**
 * Room-backed [LibraryIndex] (spec 7.4). The database lives in the app's databases folder, next to the library
 * folder, not inside it. Deleting the database never deletes a library file. A schema change drops only the
 * index tables; the next read rebuilds them from the files.
 */
@Suppress("TooManyFunctions") // One method per index operation; this class is the index contract (D48).
public class RoomLibraryIndex(
    context: Context,
    databaseName: String = DEFAULT_NAME,
) : LibraryIndex {
    private val database: LibraryIndexDatabase =
        Room
            .databaseBuilder(context.applicationContext, LibraryIndexDatabase::class.java, databaseName)
            .fallbackToDestructiveMigration(true)
            .build()
    private val dao: LibraryIndexDao = database.dao()

    override fun isStale(): Boolean = db { dao.stale() ?: true }

    override fun markStale() = db { dao.upsertState(IndexStateRow(STATE_ID, true)) }

    override fun markFresh() = db { dao.upsertState(IndexStateRow(STATE_ID, false)) }

    override fun replaceAll(
        folders: List<Folder>,
        notes: List<Note>,
    ) = db {
        database.runInTransaction(
            Runnable {
                val counts = notes.associate { it.id.value to (dao.pageCount(it.id.value) ?: 0) }
                dao.clearNotes()
                dao.clearFolders()
                dao.upsertFolders(folders.map { it.toRow() })
                dao.upsertNotes(notes.map { it.toRow(counts[it.id.value] ?: 0) })
                dao.upsertState(IndexStateRow(STATE_ID, false))
            },
        )
    }

    override fun indexedFolderIds(): Set<NodeId> = db { dao.folderIds().mapTo(HashSet()) { NodeId(it) } }

    override fun indexedNoteIds(): Set<NodeId> = db { dao.noteIds().mapTo(HashSet()) { NodeId(it) } }

    override fun putFolder(folder: Folder) = db { dao.upsertFolder(folder.toRow()) }

    override fun putNote(note: Note) = db { dao.upsertNote(note.toRow(dao.pageCount(note.id.value) ?: 0)) }

    override fun setPageCount(
        id: NodeId,
        count: Int,
    ) = db { dao.setPageCount(id.value, count) }

    override fun removeFolder(id: NodeId) = db { dao.deleteFolder(id.value) }

    override fun removeNote(id: NodeId) = db { dao.deleteNote(id.value) }

    override fun folder(id: NodeId): Folder? = db { dao.folder(id.value)?.toModel() }

    override fun note(id: NodeId): Note? = db { dao.note(id.value)?.toModel() }

    override fun allFolders(): List<Folder> = db { dao.allFolders().map { it.toModel() } }

    override fun childFolders(parentId: NodeId?): List<Folder> =
        db { dao.childFolders(parentId?.value).map { it.toModel() } }

    override fun notesIn(folderId: NodeId?): List<Note> = db { dao.notesIn(folderId?.value).map { it.toModel() } }

    override fun searchFolders(
        needle: String,
        within: NodeId?,
    ): List<Folder> {
        val pattern = likePattern(needle)
        return db {
            val rows =
                if (within == null) {
                    dao.searchFolders(pattern)
                } else {
                    dao.searchFoldersWithin(within.value, pattern)
                }
            rows.map { it.toModel() }
        }
    }

    override fun searchNotes(
        needle: String,
        within: NodeId?,
    ): List<Note> {
        val pattern = likePattern(needle)
        return db {
            val rows =
                if (within == null) {
                    dao.searchNotes(pattern)
                } else {
                    dao.searchNotesWithin(within.value, pattern)
                }
            rows.map { it.toModel() }
        }
    }

    private companion object {
        const val DEFAULT_NAME = "library-index.db"
        const val STATE_ID = 1
    }
}

/** Runs a database call. A database error becomes an IOException, which the store reports as a plain failure. */
private inline fun <T> db(block: () -> T): T =
    try {
        block()
    } catch (error: SQLiteException) {
        throw IOException("Library index unavailable", error)
    }

/** Builds a LIKE pattern that matches [needle] anywhere, ignoring case, with wildcard characters escaped. */
private fun likePattern(needle: String): String {
    val escaped =
        needle
            .lowercase(Locale.ROOT)
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    return "%$escaped%"
}

private fun Folder.toRow(): FolderRow =
    FolderRow(
        id = id.value,
        parentId = parentId?.value,
        name = name,
        nameKey = name.lowercase(Locale.ROOT),
        created = created,
        modified = modified,
    )

private fun FolderRow.toModel(): Folder =
    Folder(
        id = NodeId(id),
        parentId = parentId?.let { NodeId(it) },
        name = name,
        created = created,
        modified = modified,
    )

private fun Note.toRow(pageCount: Int): NoteRow =
    NoteRow(
        id = id.value,
        folderId = folderId?.value,
        title = title,
        titleKey = title.lowercase(Locale.ROOT),
        kind = kind.name,
        created = created,
        modified = modified,
        pageCount = pageCount,
    )

private fun NoteRow.toModel(): Note =
    Note(
        id = NodeId(id),
        folderId = folderId?.let { NodeId(it) },
        title = title,
        kind = NoteKind.valueOf(kind),
        created = created,
        modified = modified,
    )

/** One folder row. [nameKey] is the lowercased name, so search needs no case handling in SQL. */
@Entity(tableName = "folders", indices = [Index("parentId"), Index("nameKey")])
internal data class FolderRow(
    @PrimaryKey val id: String,
    val parentId: String?,
    val name: String,
    val nameKey: String,
    val created: Long,
    val modified: Long,
)

/**
 * One note row. [pageCount] is part of the index contract (spec 7.4). The page store sets it through
 * [LibraryIndex.setPageCount] (D49), and plain note writes keep the stored value.
 */
@Entity(tableName = "notes", indices = [Index("folderId"), Index("titleKey")])
internal data class NoteRow(
    @PrimaryKey val id: String,
    val folderId: String?,
    val title: String,
    val titleKey: String,
    val kind: String,
    val created: Long,
    val modified: Long,
    val pageCount: Int,
)

/** Whether the index must be rebuilt. A missing row means the index has never been filled. */
@Entity(tableName = "index_state")
internal data class IndexStateRow(
    @PrimaryKey val id: Int,
    val stale: Boolean,
)

/** Queries for the index. Each method is one index operation (D48). */
@Suppress("TooManyFunctions") // Each query is one index operation; see RoomLibraryIndex (D48).
@Dao
internal interface LibraryIndexDao {
    @Upsert
    fun upsertFolder(row: FolderRow)

    @Upsert
    fun upsertFolders(rows: List<FolderRow>)

    @Upsert
    fun upsertNote(row: NoteRow)

    @Upsert
    fun upsertNotes(rows: List<NoteRow>)

    @Upsert
    fun upsertState(row: IndexStateRow)

    @Query("DELETE FROM folders WHERE id = :id")
    fun deleteFolder(id: String)

    @Query("DELETE FROM notes WHERE id = :id")
    fun deleteNote(id: String)

    @Query("DELETE FROM folders")
    fun clearFolders()

    @Query("DELETE FROM notes")
    fun clearNotes()

    @Query("SELECT stale FROM index_state WHERE id = 1")
    fun stale(): Boolean?

    @Query("SELECT id FROM folders")
    fun folderIds(): List<String>

    @Query("SELECT id FROM notes")
    fun noteIds(): List<String>

    @Query("SELECT * FROM folders WHERE id = :id")
    fun folder(id: String): FolderRow?

    @Query("SELECT pageCount FROM notes WHERE id = :id")
    fun pageCount(id: String): Int?

    @Query("UPDATE notes SET pageCount = :count WHERE id = :id")
    fun setPageCount(
        id: String,
        count: Int,
    )

    @Query("SELECT * FROM notes WHERE id = :id")
    fun note(id: String): NoteRow?

    @Query("SELECT * FROM folders ORDER BY nameKey")
    fun allFolders(): List<FolderRow>

    @Query("SELECT * FROM folders WHERE parentId IS :parentId ORDER BY nameKey")
    fun childFolders(parentId: String?): List<FolderRow>

    @Query("SELECT * FROM notes WHERE folderId IS :folderId ORDER BY titleKey")
    fun notesIn(folderId: String?): List<NoteRow>

    @Query("SELECT * FROM folders WHERE nameKey LIKE :pattern ESCAPE '\\' ORDER BY nameKey")
    fun searchFolders(pattern: String): List<FolderRow>

    @Query(
        "WITH RECURSIVE sub(id) AS (" +
            "SELECT id FROM folders WHERE parentId = :root " +
            "UNION ALL SELECT f.id FROM folders f JOIN sub ON f.parentId = sub.id) " +
            "SELECT * FROM folders WHERE id IN (SELECT id FROM sub) AND nameKey LIKE :pattern ESCAPE '\\' " +
            "ORDER BY nameKey",
    )
    fun searchFoldersWithin(
        root: String,
        pattern: String,
    ): List<FolderRow>

    @Query("SELECT * FROM notes WHERE titleKey LIKE :pattern ESCAPE '\\' ORDER BY titleKey")
    fun searchNotes(pattern: String): List<NoteRow>

    @Query(
        "WITH RECURSIVE sub(id) AS (" +
            "SELECT id FROM folders WHERE id = :root " +
            "UNION ALL SELECT f.id FROM folders f JOIN sub ON f.parentId = sub.id) " +
            "SELECT * FROM notes WHERE folderId IN (SELECT id FROM sub) AND titleKey LIKE :pattern ESCAPE '\\' " +
            "ORDER BY titleKey",
    )
    fun searchNotesWithin(
        root: String,
        pattern: String,
    ): List<NoteRow>
}

/**
 * The index database. Version changes use a destructive migration: only these tables are dropped, and the
 * next read rebuilds them from the files (spec 7.4).
 */
@Database(
    entities = [FolderRow::class, NoteRow::class, IndexStateRow::class],
    version = 1,
    exportSchema = false,
)
internal abstract class LibraryIndexDatabase : RoomDatabase() {
    abstract fun dao(): LibraryIndexDao
}
