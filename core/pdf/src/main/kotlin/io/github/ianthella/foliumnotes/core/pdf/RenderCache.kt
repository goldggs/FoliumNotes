package io.github.ianthella.foliumnotes.core.pdf

/**
 * Keeps values until their total cost passes [budgetBytes], then drops the least recently used first.
 * A value larger than the whole budget is never kept. Not thread-safe: the owner confines it to one thread.
 *
 * [onEvict] runs for values that leave the cache, so the owner can recycle a bitmap at once.
 */
public class RenderCache<K : Any, V : Any>(
    private val budgetBytes: Long,
    private val sizeOf: (V) -> Long,
    private val onEvict: (V) -> Unit = {},
) {
    private class Entry<V>(
        val value: V,
        val cost: Long,
    )

    private val entries = LinkedHashMap<K, Entry<V>>(INITIAL_CAPACITY, LOAD_FACTOR, true)
    private var totalBytes = 0L

    /** Bytes currently held. Never above the budget. */
    public val sizeBytes: Long
        get() = totalBytes

    /** Number of values held. */
    public val size: Int
        get() = entries.size

    /** Returns the value for [key] and marks it most recently used, or null. */
    public operator fun get(key: K): V? = entries[key]?.value

    /**
     * Stores [value] under [key], replacing an earlier value for the same key. Returns false when the value is
     * too large to keep. In that case nothing is stored and the caller still owns [value].
     */
    public fun put(
        key: K,
        value: V,
    ): Boolean {
        val cost = sizeOf(value)
        if (cost > budgetBytes) {
            remove(key)
            return false
        }
        remove(key)
        entries[key] = Entry(value, cost)
        totalBytes += cost
        trim()
        return true
    }

    /** Removes [key] and passes its value to [onEvict]. */
    public fun remove(key: K) {
        val removed = entries.remove(key) ?: return
        totalBytes -= removed.cost
        onEvict(removed.value)
    }

    /** Removes everything, passing each value to [onEvict]. */
    public fun clear() {
        val all = entries.values.toList()
        entries.clear()
        totalBytes = 0L
        all.forEach { onEvict(it.value) }
    }

    private fun trim() {
        val iterator = entries.entries.iterator()
        while (totalBytes > budgetBytes && iterator.hasNext()) {
            val oldest = iterator.next()
            iterator.remove()
            totalBytes -= oldest.value.cost
            onEvict(oldest.value.value)
        }
    }

    private companion object {
        const val INITIAL_CAPACITY = 16
        const val LOAD_FACTOR = 0.75f
    }
}
