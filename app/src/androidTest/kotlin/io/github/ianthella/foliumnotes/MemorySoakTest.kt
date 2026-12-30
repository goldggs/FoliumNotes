package io.github.ianthella.foliumnotes

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.feature.editor.INK_CANVAS_TAG
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Memory soak (spec 10 and 11). Builds one large note, then opens and closes it for the length of the session, sampling
 * the Java heap after a forced collection every few cycles. Runs only when the nightly job passes the soakMinutes
 * argument, so it never runs on pull requests. Samples go to logcat under MEMORY_SOAK.
 *
 * Measures the Java heap only. Native memory from PDF rendering is not included.
 */
@RunWith(AndroidJUnit4::class)
class MemorySoakTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun heapStaysFlatWhileTheLargeNoteOpensAndCloses() {
        val minutes = InstrumentationRegistry.getArguments().getString("soakMinutes")?.toLongOrNull()
        assumeTrue("Runs only in the nightly soak job (soakMinutes argument).", minutes != null && minutes > 0)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = "Soak ${UUID.randomUUID()}"
        compose.createNoteAndOpen(context, title)
        repeat(LARGE_NOTE_STROKES) { index ->
            val y = 120f + index * 2f
            compose.mouseStroke(from = Offset(60f, y), to = Offset(500f, y))
        }
        compose.waitForIdle()
        Espresso.pressBack()
        compose.waitUntilExactlyOneExists(hasText(title), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)

        val endAt = SystemClock.elapsedRealtime() + minutes!! * 60_000L
        val samples = mutableListOf<Long>()
        var cycles = 0
        while (SystemClock.elapsedRealtime() < endAt) {
            compose.onAllNodesWithText(title).onFirst().performClick()
            compose.waitUntilExactlyOneExists(hasTestTag(INK_CANVAS_TAG), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
            compose.waitForIdle()
            Espresso.pressBack()
            compose.waitUntilExactlyOneExists(hasText(title), timeoutMillis = PAGE_LOAD_TIMEOUT_MS)
            cycles++
            if (cycles % SAMPLE_EVERY_CYCLES == 0) {
                samples += sampleJavaHeap()
                Log.i(TAG, "cycle $cycles heapBytes=${samples.last()}")
            }
        }

        // The first sample is warm-up (class loading, first render caches). Growth is measured after it.
        val steady = samples.drop(1)
        assertThat(steady).isNotEmpty()
        val growth = steady.last() - steady.first()
        Log.i(TAG, "cycles=$cycles growthBytes=$growth peakBytes=${samples.max()}")
        assertThat(growth).isLessThan(GROWTH_BUDGET_BYTES)
        assertThat(samples.max()).isLessThan(HEAP_BUDGET_BYTES)
    }

    // A forced collection is the measurement here: it makes the heap figure stable before it is recorded.
    @Suppress("ExplicitGarbageCollectionCall")
    private fun sampleJavaHeap(): Long {
        Runtime.getRuntime().gc()
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }

    private companion object {
        const val TAG = "MEMORY_SOAK"
        const val LARGE_NOTE_STROKES = 200
        const val SAMPLE_EVERY_CYCLES = 10
        const val GROWTH_BUDGET_BYTES = 20L * 1024 * 1024
        const val HEAP_BUDGET_BYTES = 200L * 1024 * 1024
    }
}
