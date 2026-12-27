package io.github.goldggs.foliumnotes.core.common

/** Explicit result for every repository call. Consumers must handle each state. */
public sealed interface Outcome<out T> {
    public data object Loading : Outcome<Nothing>
    public data class Success<T>(public val value: T) : Outcome<T>
    public data class Failure(public val reason: FailureReason) : Outcome<Nothing>
}

/** Plain, user-facing failure categories. Raw exception text is never shown to users. */
public enum class FailureReason {
    NOT_FOUND,
    UNREADABLE,
    UNSUPPORTED_VERSION,
    NO_SPACE,
    NO_NETWORK,
    DENIED,
    UNKNOWN,
}
