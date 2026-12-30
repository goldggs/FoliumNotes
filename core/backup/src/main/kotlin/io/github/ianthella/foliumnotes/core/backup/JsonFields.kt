package io.github.ianthella.foliumnotes.core.backup

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** The string value of [key], or null when it is missing or JSON null. */
internal fun JsonObject.optionalString(key: String): String? =
    this[key]?.takeUnless { it is JsonNull }?.jsonPrimitive?.contentOrNull

internal fun JsonObject.toBytes(): ByteArray = toString().toByteArray(Charsets.UTF_8)
