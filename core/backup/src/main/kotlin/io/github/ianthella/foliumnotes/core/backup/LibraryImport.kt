package io.github.ianthella.foliumnotes.core.backup

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The outcome of planning an import: the files to write under the library root, or the reason for refusing. */
public sealed interface ImportPlan {
    /** The import can run. [files] are keyed by archive path, with every folder and note under a new ID. */
    public class Ready(
        public val files: Map<String, ByteArray>,
        public val wrapperId: String,
    ) : ImportPlan

    /** The archive cannot be imported. Nothing is written. */
    public class Refused(
        public val problem: BackupProblem,
        public val detail: String,
    ) : ImportPlan
}

/**
 * Re-keys a library archive for import. Every folder and note gets a new ID, so an import never overwrites existing
 * content. The top-level items move under a new wrapper folder inside the target folder.
 */
public object LibraryImport {
    /**
     * Plans the import of [files]. [wrapperName] names the new folder, [parentId] is the target folder (null for the
     * library root), [createdAt] is the time written into the wrapper, and [newId] supplies fresh IDs.
     */
    public fun planImport(
        files: Map<String, ByteArray>,
        wrapperName: String,
        parentId: String?,
        createdAt: Long,
        newId: () -> String,
    ): ImportPlan {
        val layout =
            LibraryLayout.parse(files)
                ?: return ImportPlan.Refused(BackupProblem.NOT_A_LIBRARY, "The backup has an unexpected layout")
        val folderNew = layout.folders.keys.associateWith { newId() }
        val noteNew = layout.notes.keys.associateWith { newId() }
        val wrapper = newId()
        val out = sortedMapOf<String, ByteArray>()
        for ((oldId, obj) in layout.folders) {
            val freshId = folderNew.getValue(oldId)
            val newParent = remap(obj.optionalString("parentId"), folderNew, wrapper)
            out["folders/$freshId/folder.json"] = rewrite(obj, freshId, "parentId", newParent).toBytes()
        }
        for ((oldId, obj) in layout.notes) {
            val freshId = noteNew.getValue(oldId)
            val newFolder = remap(obj.optionalString("folderId"), folderNew, wrapper)
            out["notes/$freshId/note.json"] = rewrite(obj, freshId, "folderId", newFolder).toBytes()
        }
        for ((path, bytes) in files.filterKeys { !it.endsWith("/folder.json") && !it.endsWith("/note.json") }) {
            val parts = path.split('/')
            val freshId = (if (parts[0] == "folders") folderNew else noteNew).getValue(parts[1])
            out["${parts[0]}/$freshId/${parts.drop(2).joinToString("/")}"] = bytes
        }
        out["folders/$wrapper/folder.json"] = wrapperObject(wrapper, parentId, wrapperName, createdAt).toBytes()
        return ImportPlan.Ready(out, wrapper)
    }

    private fun remap(
        oldId: String?,
        folderNew: Map<String, String>,
        wrapper: String,
    ): String = oldId?.let { folderNew[it] } ?: wrapper

    private fun rewrite(
        obj: JsonObject,
        id: String,
        key: String,
        value: String,
    ): JsonObject = JsonObject(obj + mapOf("id" to JsonPrimitive(id), key to JsonPrimitive(value)))

    private fun wrapperObject(
        id: String,
        parentId: String?,
        name: String,
        createdAt: Long,
    ): JsonObject =
        JsonObject(
            mapOf(
                "version" to JsonPrimitive(1),
                "id" to JsonPrimitive(id),
                "parentId" to (parentId?.let { JsonPrimitive(it) } ?: JsonNull),
                "name" to JsonPrimitive(name),
                "created" to JsonPrimitive(createdAt),
                "modified" to JsonPrimitive(createdAt),
            ),
        )
}
