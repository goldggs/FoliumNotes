package io.github.goldggs.foliumnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import io.github.goldggs.foliumnotes.feature.editor.R as EditorR

/** Diagnostic: which gestures register on the canvas, and whether a tool change stops them. */
class GestureDiagnosticTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun gesturesAroundAToolChange() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        fun text(id: Int) = context.getString(id)
        val title = "Diag ${UUID.randomUUID().toString().take(8)}"
        compose.createNoteAndOpen(context, title)

        compose.mouseStroke(from = Offset(100f, 300f), to = Offset(300f, 300f))
        val a = compose.inkDescription()
        compose.mouseStroke(from = Offset(100f, 500f), to = Offset(300f, 500f))
        val b = compose.inkDescription()
        compose.onNodeWithText(text(EditorR.string.tool_stroke_eraser)).performScrollTo().performClick()
        compose.mouseStroke(from = Offset(150f, 300f), to = Offset(250f, 300f))
        val c = compose.inkDescription()
        compose
            .onAllNodesWithText(text(EditorR.string.tool_pen))
            .onFirst()
            .performScrollTo()
            .performClick()
        compose.mouseStroke(from = Offset(100f, 700f), to = Offset(300f, 700f))
        val d = compose.inkDescription()
        throw AssertionError("pen1=$a pen2=$b eraserDrag=$c penAfterTool=$d")
    }
}
