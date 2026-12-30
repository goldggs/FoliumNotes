package io.github.ianthella.foliumnotes.core.common

/** Explicit result for every repository call. Consumers must handle each state. */
public sealed interface Outcome<out T> {
    /** A request is in progress. */
    public data object Loading : Outcome<Nothing>

    /** The request finished with [value]. */
    public data class Success<T>(
        public val value: T,
    ) : Outcome<T>

    /** The request failed. [reason] is safe to map to a plain message. */
    public data class Failure(
        public val reason: FailureReason,
    ) : Outcome<Nothing>
}

/** Plain, user-facing failure categories. Raw exception text is never shown to users. */
public enum class FailureReason {
    NOT_FOUND,
    UNREADABLE,
    UNSUPPORTED_VERSION,
    NO_SPACE,
    NO_NETWORK,
    DENIED,
    INVALID_NAME,
    NAME_TAKEN,
    INVALID_MOVE,
    PDF_PASSWORD,
    PDF_UNREADABLE,
    UNKNOWN,
}
