package io.github.ianthella.foliumnotes.feature.editor

/**
 * Decides whether a finger touch is a resting palm. While a pen is in use, touches that start shortly after pen
 * input are palm contact, so they neither pan nor draw. Pure, so it is tested on the JVM.
 */
internal object PalmRejection {
    /** A touch this soon after the last pen event is treated as a palm. */
    const val HOLD_OFF_MS: Long = 1_000L

    fun isPalm(
        touchMillis: Long,
        lastPenMillis: Long?,
    ): Boolean {
        if (lastPenMillis == null) return false
        val since = touchMillis - lastPenMillis
        return since in 0..HOLD_OFF_MS
    }
}
