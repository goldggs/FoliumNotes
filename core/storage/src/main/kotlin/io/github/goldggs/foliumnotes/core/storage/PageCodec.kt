package io.github.goldggs.foliumnotes.core.storage

import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.ink.PageTemplate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject

/** One entry of a note's page index: a stable page id and its template. Strokes live in the ink file. */
internal data class PageRef(
    val id: String,
    val template: PageTemplate,
)

internal const val PAGE_FORMAT: String = "foliumnotes-pages"
internal const val PAGE_FORMAT_VERSION: Int = 1

private val pageJson = Json { ignoreUnknownKeys = true }

/**
 * Page index at notes/<id>/pages/index.json. Page order comes from this list. Unknown templates read as
 * blank. A newer version is refused, not guessed at.
 */
internal fun encodePageIndex(pages: List<PageRef>): String =
    buildJsonObject {
        put("format", PAGE_FORMAT)
        put("version", PAGE_FORMAT_VERSION)
        putJsonArray("pages") {
            pages.forEach { page ->
                addJsonObject {
                    put("id", page.id)
                    put("template", page.template.id)
                }
            }
        }
    }.toString()

internal fun decodePageIndex(text: String): List<PageRef> {
    val root: JsonObject = pageJson.parseToJsonElement(text).let {
        requireNotNull(it as? JsonObject) { "Page index is not an object" }
    }
    require(root["format"]?.jsonPrimitive?.content == PAGE_FORMAT) { "Not a page index" }
    val version = root["version"]?.jsonPrimitive?.content?.toIntOrNull() ?: error("Page index has no version")
    if (version > PAGE_FORMAT_VERSION) throw LibraryFailure(FailureReason.UNSUPPORTED_VERSION)
    val entries: JsonArray = root["pages"]?.jsonArray ?: error("Page index has no pages")
    return entries.map { element ->
        val obj = element.jsonObject
        PageRef(
            id = obj.getValue("id").jsonPrimitive.content,
            template = PageTemplate.fromId(obj["template"]?.jsonPrimitive?.content.orEmpty()),
        )
    }
}
