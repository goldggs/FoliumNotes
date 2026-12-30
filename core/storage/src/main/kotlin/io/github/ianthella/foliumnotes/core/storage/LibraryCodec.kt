package io.github.ianthella.foliumnotes.core.storage

import io.github.ianthella.foliumnotes.core.model.Folder
import io.github.ianthella.foliumnotes.core.model.NodeId
import io.github.ianthella.foliumnotes.core.model.Note
import io.github.ianthella.foliumnotes.core.model.NoteKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/** Current version of every JSON file in the library (spec 7.1). */
internal const val LIBRARY_FORMAT_VERSION: Int = 1

/** Name written into format.json so a wrong folder is recognised. */
internal const val LIBRARY_FORMAT_NAME: String = "foliumnotes-library"

private val json = Json { ignoreUnknownKeys = true }

/** Thrown when a file was written by a newer app. The file is skipped, never deleted. */
internal class UnsupportedVersionException(
    version: Int,
) : IllegalArgumentException("Format version $version is newer than $LIBRARY_FORMAT_VERSION")

internal fun encodeFormat(): String =
    buildJsonObject {
        put("format", LIBRARY_FORMAT_NAME)
        put("version", LIBRARY_FORMAT_VERSION)
    }.toString()

/** Reads the version from format.json. Throws IllegalArgumentException when the file is not valid. */
internal fun decodeFormatVersion(text: String): Int {
    val obj = json.parseToJsonElement(text).jsonObject
    require(obj.optionalString("format") == LIBRARY_FORMAT_NAME) { "Not a library" }
    return obj.field("version").int
}

internal fun encodeFolder(folder: Folder): String =
    buildJsonObject {
        put("version", LIBRARY_FORMAT_VERSION)
        put("id", folder.id.value)
        put("parentId", folder.parentId?.let { JsonPrimitive(it.value) } ?: JsonNull)
        put("name", folder.name)
        put("created", folder.created)
        put("modified", folder.modified)
    }.toString()

internal fun decodeFolder(text: String): Folder {
    val obj = checkedObject(text)
    return Folder(
        id = NodeId(obj.field("id").content),
        parentId = obj.optionalString("parentId")?.let { NodeId(it) },
        name = obj.field("name").content,
        created = obj.field("created").long,
        modified = obj.field("modified").long,
    )
}

internal fun encodeNote(note: Note): String =
    buildJsonObject {
        put("version", LIBRARY_FORMAT_VERSION)
        put("id", note.id.value)
        put("folderId", note.folderId?.let { JsonPrimitive(it.value) } ?: JsonNull)
        put("title", note.title)
        put("kind", note.kind.name)
        put("created", note.created)
        put("modified", note.modified)
    }.toString()

internal fun decodeNote(text: String): Note {
    val obj = checkedObject(text)
    return Note(
        id = NodeId(obj.field("id").content),
        folderId = obj.optionalString("folderId")?.let { NodeId(it) },
        title = obj.field("title").content,
        kind = NoteKind.valueOf(obj.field("kind").content),
        created = obj.field("created").long,
        modified = obj.field("modified").long,
    )
}

private fun checkedObject(text: String): JsonObject {
    val obj = json.parseToJsonElement(text).jsonObject
    val version = obj.field("version").int
    if (version > LIBRARY_FORMAT_VERSION) throw UnsupportedVersionException(version)
    return obj
}

private fun JsonObject.optionalString(key: String): String? =
    this[key]?.takeUnless { it is JsonNull }?.jsonPrimitive?.contentOrNull

/** Required field. A missing or non-primitive value raises IllegalArgumentException. */
private fun JsonObject.field(key: String): JsonPrimitive =
    (this[key] as? JsonPrimitive) ?: throw IllegalArgumentException("Missing $key")
