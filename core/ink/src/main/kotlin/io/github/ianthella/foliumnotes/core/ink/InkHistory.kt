package io.github.ianthella.foliumnotes.core.ink

/**
 * Undo and redo over whole snapshots. Each [record] is one step, so a gesture must be recorded once,
 * when it ends. History is unlimited within a session unless [limit] is set (spec 6.4).
 */
public class InkHistory<T>(
    initial: T,
    private val limit: Int = Int.MAX_VALUE,
) {
    private val undoSteps = ArrayDeque<T>()
    private val redoSteps = ArrayDeque<T>()

    init {
        require(limit >= 1) { "History must keep at least one step" }
    }

    /** The snapshot now in effect. */
    public var current: T = initial
        private set

    public val canUndo: Boolean get() = undoSteps.isNotEmpty()
    public val canRedo: Boolean get() = redoSteps.isNotEmpty()

    /** Makes [next] the current snapshot and clears redo. */
    public fun record(next: T) {
        undoSteps.addLast(current)
        if (undoSteps.size > limit) undoSteps.removeFirst()
        current = next
        redoSteps.clear()
    }

    /** Steps back. Returns false when there is nothing to undo. */
    public fun undo(): Boolean {
        if (undoSteps.isEmpty()) return false
        redoSteps.addLast(current)
        current = undoSteps.removeLast()
        return true
    }

    /** Steps forward. Returns false when there is nothing to redo. */
    public fun redo(): Boolean {
        if (redoSteps.isEmpty()) return false
        undoSteps.addLast(current)
        current = redoSteps.removeLast()
        return true
    }
}
