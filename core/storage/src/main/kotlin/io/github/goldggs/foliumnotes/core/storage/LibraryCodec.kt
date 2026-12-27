package io.github.goldggs.foliumnotes.core.storage

import io.github.goldggs.foliumnotes.core.model.Folder
import io.github.goldggs.foliumnotes.core.model.Note
import io.github.goldggs.foliumnotes.core.model.NodeId
import io.github.goldggs.foliumnotes.core.model.NoteKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Current version of every JSON file in the library (spec 7.1). */
internal const val LIBRARY_FORMAT_VERSION: Int = 1

/** Name written into format.json so a wrong folder is recognised. */
internal const val LIBRARY_FORMAT_NAME: String = "foliumnotes-library"

private val json = Json { ignoreUnknownKeys = true }

/** Thrown when a file was written by a newer app. The file is skipped, never deleted. */
internal class UnsupportedVersionException(version: Int) :
    IllegalArgumentException("Format version $version is newer than $LIBRARY_FORMAT_VERSION")

internal fun encodeFormat(): String = buildJsonObject {
    put("format", LIBRARY_FORMAT_NAME)
    put("version", LIBRARY_FORMAT_VERSION)
}.toString()

/** Reads the version from format.json. Throws IllegalArgumentException when the file is not valid. */
internal fun decodeFormatVersion(text: String): Int {
    val obj = json.parseToJsonElement(text).jsonObject
    if (obj.optionalString("format") != LIBRARY_FORMAT_NAME) throw IllegalArgumentException("Not a library")
    return obj.requireInt("version")
}

internal fun encodeFolder(folder: Folder): String = buildJsonObject {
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
        id = NodeId(obj.requireString("id")),
        parentId = obj.optionalString("parentId")?.let { NodeId(it) },
        name = obj.requireString("name"),
        created = obj.requireLong("created"),
        modified = obj.requireLong("modified"),
    )
}

internal fun encodeNote(note: Note): String = buildJsonObject {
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
        id = NodeId(obj.requireString("id")),
        folderId = obj.optionalString("folderId")?.let { NodeId(it) },
        title = obj.requireString("title"),
        kind = NoteKind.valueOf(obj.requireString("kind")),
        created = obj.requireLong("created"),
        modified = obj.requireLong("modified"),
    )
}

private fun checkedObject(text: String): JsonObject {
    val obj = json.parseToJsonElement(text).jsonObject
    val version = obj.requireInt("version")
    if (version > LIBRARY_FORMAT_VERSION) throw UnsupportedVersionException(version)
    return obj
}

private fun JsonObject.optionalString(key: String): String? =
    this[key]?.takeUnless { it is JsonNull }?.jsonPrimitive?.contentOrNull

private fun JsonObject.requireString(key: String): String =
    optionalString(key) ?: throw IllegalArgumentException("Missing $key")

private fun JsonObject.requireLong(key: String): Long =
    this[key]?.jsonPrimitive?.longOrNull ?: throw IllegalArgumentException("Missing $key")

private fun JsonObject.requireInt(key: String): Int =
    this[key]?.jsonPrimitive?.intOrNull ?: throw IllegalArgumentException("Missing $key")
