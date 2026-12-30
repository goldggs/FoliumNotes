package io.github.ianthella.foliumnotes.core.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Folders and notes found in an archive, keyed by their IDs in the archive. */
internal class Layout(
    val folders: Map<String, JsonObject>,
    val notes: Map<String, JsonObject>,
)

/** Checks that an archive has the library layout (spec 7.1) and nothing else. */
internal object LibraryLayout {
    private const val VERSION = 1
    private const val MAX_EXTRA_STEPS = 1
    private const val MIN_PARTS = 3
    private val json = Json { ignoreUnknownKeys = true }
    private val idPattern = Regex("[A-Za-z0-9-]{1,64}")
    private val pagePattern = Regex("pages/[0-9]{1,6}\\.json")
    private val inkPattern = Regex("ink/[0-9]{1,6}\\.bin")

    private enum class Kind { FOLDER, NOTE, ASSET, UNKNOWN }

    private class Record(
        val kind: Kind,
        val id: String,
        val obj: JsonObject?,
    )

    /** Returns the layout, or null when any file is outside the layout, unreadable, or inconsistent. */
    fun parse(files: Map<String, ByteArray>): Layout? {
        val records = files.map { (path, bytes) -> record(path, bytes) }
        if (records.any { it == null }) return null
        val known = records.filterNotNull()
        val folders = known.objectsOf(Kind.FOLDER)
        val notes = known.objectsOf(Kind.NOTE)
        val assetOwners = known.filter { it.kind == Kind.ASSET }.map { it.id }
        val references = referencesExist(notes, "folderId", folders) && referencesExist(folders, "parentId", folders)
        val valid = assetOwners.all { it in notes } && references && acyclic(folders)
        return if (valid) Layout(folders, notes) else null
    }

    /** True when every item's [key] is null or names a folder in the archive. */
    private fun referencesExist(
        items: Map<String, JsonObject>,
        key: String,
        folders: Map<String, JsonObject>,
    ): Boolean = items.values.all { item -> item.optionalString(key)?.let { it in folders } ?: true }

    private fun List<Record>.objectsOf(kind: Kind): Map<String, JsonObject> =
        filter { it.kind == kind }.mapNotNull { record -> record.obj?.let { record.id to it } }.toMap()

    private fun record(
        path: String,
        bytes: ByteArray,
    ): Record? {
        val parts = path.split('/')
        return when (classify(parts)) {
            Kind.FOLDER -> parseObject(bytes)?.let { Record(Kind.FOLDER, parts[1], it) }
            Kind.NOTE -> parseObject(bytes)?.let { Record(Kind.NOTE, parts[1], it) }
            Kind.ASSET -> Record(Kind.ASSET, parts[1], null)
            Kind.UNKNOWN -> null
        }
    }

    private fun classify(parts: List<String>): Kind {
        if (parts.size < MIN_PARTS || !idPattern.matches(parts[1])) return Kind.UNKNOWN
        val rest = parts.drop(2).joinToString("/")
        return when {
            parts[0] == "folders" && rest == "folder.json" -> Kind.FOLDER
            parts[0] != "notes" -> Kind.UNKNOWN
            rest == "note.json" -> Kind.NOTE
            rest == "pdf/source.pdf" || rest.matches(pagePattern) || rest.matches(inkPattern) -> Kind.ASSET
            else -> Kind.UNKNOWN
        }
    }

    private fun parseObject(bytes: ByteArray): JsonObject? =
        runCatching {
            val obj = json.parseToJsonElement(bytes.toString(Charsets.UTF_8)).jsonObject
            val version = obj["version"]?.jsonPrimitive?.intOrNull
            obj.takeIf { version != null && version <= VERSION }
        }.getOrNull()

    private fun acyclic(folders: Map<String, JsonObject>): Boolean =
        folders.keys.all { start ->
            var current: String? = start
            var steps = 0
            while (current != null && steps <= folders.size + MAX_EXTRA_STEPS) {
                current = folders[current]?.optionalString("parentId")
                steps++
            }
            current == null
        }
}
