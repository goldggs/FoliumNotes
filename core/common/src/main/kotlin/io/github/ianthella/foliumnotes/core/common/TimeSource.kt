package io.github.ianthella.foliumnotes.core.common

/** Source of wall-clock time. Injected so tests control timestamps. */
public fun interface TimeSource {
    /** Milliseconds since the Unix epoch. */
    public fun nowMillis(): Long
}

/** Production clock. */
public object SystemTimeSource : TimeSource {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
