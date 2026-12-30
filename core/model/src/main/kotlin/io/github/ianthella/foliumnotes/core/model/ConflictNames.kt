package io.github.ianthella.foliumnotes.core.model

/**
 * Chooses a name that does not clash with existing names in the same folder.
 * Used by backup import (spec 6.8): conflicts get a number appended, nothing is overwritten.
 */
public object ConflictNames {
    private val numbered = Regex("^(.*) \\((\\d+)\\)$")

    /**
     * Returns [desired] when it is free, otherwise "[desired] (2)", "[desired] (3)", and so on.
     * Comparison is case-insensitive because the file systems on Android and most desktops are.
     */
    public fun resolve(
        desired: String,
        existing: Collection<String>,
    ): String {
        val taken = existing.mapTo(HashSet()) { it.lowercase() }
        if (desired.lowercase() !in taken) return desired
        val base = numbered.matchEntire(desired)?.groupValues?.get(1) ?: desired
        var n = 2
        while (true) {
            val candidate = "$base ($n)"
            if (candidate.lowercase() !in taken) return candidate
            n++
        }
    }
}
