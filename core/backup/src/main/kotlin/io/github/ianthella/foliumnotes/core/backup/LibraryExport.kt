package io.github.ianthella.foliumnotes.core.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File

/** Collects the library files that belong to a folder subtree, keyed by their archive paths. */
public object LibraryExport {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Collects the subtree below [folderId] from the library at [root]. A null [folderId] collects the whole library.
     * Unreadable folder or note JSON is skipped, as the library itself skips it. The root of a subtree is written with
     * no parent, because its parent is not in the archive. The import places it under a new wrapper folder.
     */
    public fun collect(
        root: File,
        folderId: String?,
    ): Map<String, ByteArray> {
        val folderIds = subtreeFolderIds(root, folderId)
        val files = sortedMapOf<String, ByteArray>()
        folderIds.forEach { addTree(root, "folders/$it", files) }
        notesIn(root, folderId, folderIds).forEach { addTree(root, "notes/$it", files) }
        if (folderId != null) detachRoot(folderId, files)
        return files
    }

    private fun detachRoot(
        folderId: String,
        files: MutableMap<String, ByteArray>,
    ) {
        val path = "folders/$folderId/folder.json"
        val text = files[path]?.toString(Charsets.UTF_8) ?: return
        val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        files[path] = JsonObject(obj + ("parentId" to JsonNull)).toString().toByteArray(Charsets.UTF_8)
    }

    private fun addTree(
        root: File,
        relative: String,
        into: MutableMap<String, ByteArray>,
    ) {
        val dir = File(root, relative)
        if (!dir.isDirectory) return
        dir.walkTopDown().filter { it.isFile }.forEach { file ->
            into[file.relativeTo(root).invariantSeparatorsPath] = file.readBytes()
        }
    }

    private fun subtreeFolderIds(
        root: File,
        folderId: String?,
    ): Set<String> {
        val parents = readParents(File(root, "folders"), "folder.json", "parentId")
        if (folderId == null) return parents.keys
        val chosen = mutableSetOf(folderId)
        var grew = true
        while (grew) {
            grew = false
            for ((id, parent) in parents) {
                if (id !in chosen && parent != null && parent in chosen) {
                    chosen += id
                    grew = true
                }
            }
        }
        return chosen.filter { it in parents }.toSet()
    }

    private fun notesIn(
        root: File,
        folderId: String?,
        folderIds: Set<String>,
    ): List<String> {
        val noteFolders = readParents(File(root, "notes"), "note.json", "folderId")
        return noteFolders
            .filter { (_, folder) -> folderId == null || (folder != null && folder in folderIds) }
            .keys
            .sorted()
    }

    /** Maps each directory name to the value of [key] in the JSON file [name] inside it. */
    private fun readParents(
        dir: File,
        name: String,
        key: String,
    ): Map<String, String?> {
        val result = sortedMapOf<String, String?>()
        dir.listFiles().orEmpty().filter { it.isDirectory }.forEach { child ->
            readObject(File(child, name))?.let { result[child.name] = it.optionalString(key) }
        }
        return result
    }

    /** Reads a library JSON file. A missing or unreadable file gives null. */
    private fun readObject(file: File): JsonObject? =
        if (!file.isFile) {
            null
        } else {
            runCatching { json.parseToJsonElement(file.readText()).jsonObject }.getOrNull()
        }
}
