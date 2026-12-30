package io.github.ianthella.foliumnotes.core.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PageModelTest {
    @Test
    fun templateIdsRoundTripAndUnknownIsBlank() {
        PageTemplate.entries.forEach { assertThat(PageTemplate.fromId(it.id)).isEqualTo(it) }
        assertThat(PageTemplate.fromId("sketchy")).isEqualTo(PageTemplate.BLANK)
    }

    @Test
    fun everyPenSurvivesAnInkFileRoundTrip() {
        val strokes =
            PenType.entries.map { pen ->
                InkStroke(pen.id, 0xFF112233.toInt(), pen.dynamics.widthSteps[2], listOf(InkPoint(1f, 2f, 0.5f, 3L)))
            }
        assertThat(InkCodec.decode(InkCodec.encode(strokes))).isEqualTo(strokes)
    }
}
