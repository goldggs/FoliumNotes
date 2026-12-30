package io.github.ianthella.foliumnotes.core.model

/** Stable identifier. Random UUID text, never derived from names. */
@JvmInline
public value class NodeId(
    public val value: String,
) {
    init {
        require(value.isNotBlank()) { "NodeId must not be blank" }
    }
}
