package io.github.ianthella.foliumnotes.core.storage

import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal const val PAGE_FORMAT: String = "foliumnotes-page"
internal const val PAGE_FORMAT_VERSION: Int = 1

private val pageJson = Json { ignoreUnknownKeys = true }

/**
 * Page metadata at notes/<id>/pages/<n>.json (spec 7.1). Holds the template. Strokes live in the ink file.
 * Unknown templates read as blank. A newer format version is refused, never guessed at.
 */
internal fun encodePageMeta(template: PageTemplate): String =
    buildJsonObject {
        put("format", PAGE_FORMAT)
        put("version", PAGE_FORMAT_VERSION)
        put("template", template.id)
    }.toString()

internal fun decodePageMeta(text: String): PageTemplate {
    val root = pageJson.parseToJsonElement(text) as? JsonObject ?: unreadable()
    if (root["format"]?.jsonPrimitive?.content != PAGE_FORMAT) unreadable()
    val version = root["version"]?.jsonPrimitive?.content?.toIntOrNull() ?: unreadable()
    if (version > PAGE_FORMAT_VERSION) throw LibraryFailure(FailureReason.UNSUPPORTED_VERSION)
    return PageTemplate.fromId(root["template"]?.jsonPrimitive?.content.orEmpty())
}

private fun unreadable(): Nothing = throw LibraryFailure(FailureReason.UNREADABLE)
