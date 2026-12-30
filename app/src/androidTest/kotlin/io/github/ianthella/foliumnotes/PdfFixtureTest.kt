package io.github.ianthella.foliumnotes

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.ianthella.foliumnotes.core.pdf.PdfFailure
import io.github.ianthella.foliumnotes.core.pdf.PdfPageRenderer
import io.github.ianthella.foliumnotes.core.pdf.PdfProbeResult
import io.github.ianthella.foliumnotes.core.pdf.probePdf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.UUID

/**
 * The PDF fixtures on the device: a corrupt file, a password-protected file, and a 200-page file. Also the render
 * timing gate for the 200-page file. The gate values are in PERFORMANCE.md.
 */
class PdfFixtureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var directory: File

    @Before
    fun setUp() {
        directory = File(context.cacheDir, "pdf-fixtures-${UUID.randomUUID().toString().take(8)}")
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun aCorruptFileIsReportedUnreadable() {
        val result = probePdf(copyFixture("corrupt.pdf", directory))
        assertThat(result).isInstanceOf(PdfProbeResult.Unreadable::class.java)
        assertThat((result as PdfProbeResult.Unreadable).reason).isEqualTo(PdfFailure.CORRUPT)
    }

    @Test
    fun aPasswordProtectedFileIsReportedAsSuch() {
        val result = probePdf(copyFixture("password.pdf", directory))
        assertThat(result).isInstanceOf(PdfProbeResult.PasswordProtected::class.java)
    }

    @Test
    fun aTwoHundredPageFileHasTwoHundredPages() {
        val result = probePdf(copyFixture("pages200.pdf", directory))
        assertThat(result).isEqualTo(PdfProbeResult.Ready(200))
    }

    /**
     * Renders every page of the 200-page file once, in order, and checks the timing and the cache budget. Each page
     * is a cache miss, so the numbers are real render times. Prints the figures for the evidence record.
     */
    @Test
    fun rendering200PagesMeetsTheTimingGate() =
        runBlocking {
            val file = copyFixture("pages200.pdf", directory)
            val renderer = PdfPageRenderer()
            val millis = LongArray(PAGES)
            for (number in 1..PAGES) {
                val start = System.nanoTime()
                val bitmap = renderer.render(file, number)
                millis[number - 1] = (System.nanoTime() - start) / NANOS_PER_MILLI
                assertThat(bitmap).isNotNull()
            }
            val sorted = millis.sorted()
            val median = sorted[PAGES / 2]
            val p95 = sorted[PAGES * 95 / 100]
            val max = sorted.last()
            // Read from logcat by the CI script (tag PDF_TIMING); test stdout is not kept in the reports.
            Log.i(
                "PDF_TIMING",
                "pages=$PAGES median_ms=$median p95_ms=$p95 max_ms=$max cached_bytes=${renderer.cachedBytes}",
            )
            assertThat(renderer.cachedBytes).isAtMost(PdfPageRenderer.DEFAULT_BUDGET_BYTES)
            assertThat(renderer.cachedBytes).isGreaterThan(0L)
            assertThat(median).isLessThan(MEDIAN_GATE_MS)
            assertThat(p95).isLessThan(P95_GATE_MS)
            renderer.release(file)
        }

    private companion object {
        const val PAGES = 200
        const val NANOS_PER_MILLI = 1_000_000L
        const val MEDIAN_GATE_MS = 150L
        const val P95_GATE_MS = 400L
    }
}
