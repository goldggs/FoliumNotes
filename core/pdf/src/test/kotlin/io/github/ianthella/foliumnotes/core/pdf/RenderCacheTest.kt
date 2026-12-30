package io.github.ianthella.foliumnotes.core.pdf

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RenderCacheTest {
    private val evicted = mutableListOf<String>()
    private val cache =
        RenderCache<Int, String>(budgetBytes = 10, sizeOf = { it.length.toLong() }, onEvict = {
            evicted +=
                it
        })

    @Test
    fun aValueIsKeptUntilTheBudgetIsPassed() {
        assertThat(cache.put(1, "aaaa")).isTrue()
        assertThat(cache.put(2, "bbbb")).isTrue()
        assertThat(cache.sizeBytes).isEqualTo(8)
        assertThat(evicted).isEmpty()
    }

    @Test
    fun theLeastRecentlyUsedValueIsEvictedFirst() {
        cache.put(1, "aaaa")
        cache.put(2, "bbbb")
        assertThat(cache[1]).isEqualTo("aaaa") // page 1 is now the most recent
        cache.put(3, "cccc")
        assertThat(evicted).containsExactly("bbbb")
        assertThat(cache[1]).isEqualTo("aaaa")
        assertThat(cache[2]).isNull()
        assertThat(cache.sizeBytes).isAtMost(10L)
    }

    @Test
    fun aValueLargerThanTheBudgetIsNotKept() {
        cache.put(1, "aaaa")
        assertThat(cache.put(2, "x".repeat(11))).isFalse()
        assertThat(cache[2]).isNull()
        assertThat(cache.sizeBytes).isEqualTo(4)
    }

    @Test
    fun replacingAKeyEvictsTheOldValueOnce() {
        cache.put(1, "aaaa")
        cache.put(1, "bbbbb")
        assertThat(evicted).containsExactly("aaaa")
        assertThat(cache.sizeBytes).isEqualTo(5)
        assertThat(cache.size).isEqualTo(1)
    }

    @Test
    fun clearEvictsEverythingAndResetsTheSize() {
        cache.put(1, "aaaa")
        cache.put(2, "bbbb")
        cache.clear()
        assertThat(evicted).containsExactly("aaaa", "bbbb")
        assertThat(cache.sizeBytes).isEqualTo(0)
        assertThat(cache.size).isEqualTo(0)
    }
}
