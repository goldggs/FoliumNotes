package io.github.ianthella.foliumnotes.core.model

/** Rules for names typed by the user: folders, notes, and PDFs. */
public object NameRules {
    /** Longest allowed name, in characters. */
    public const val MAX_LENGTH: Int = 100

    private val forbidden = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

    /** Returns the problem with [name], or null when the name is acceptable. */
    public fun problemWith(name: String): NameProblem? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> NameProblem.EMPTY
            trimmed.length > MAX_LENGTH -> NameProblem.TOO_LONG
            forbidden.containsMatchIn(trimmed) -> NameProblem.INVALID_CHARACTERS
            else -> null
        }
    }

    /** Removes surrounding whitespace. Call only after [problemWith] returned null. */
    public fun normalize(name: String): String = name.trim()
}

/** Why a name was refused. */
public enum class NameProblem { EMPTY, TOO_LONG, INVALID_CHARACTERS }
