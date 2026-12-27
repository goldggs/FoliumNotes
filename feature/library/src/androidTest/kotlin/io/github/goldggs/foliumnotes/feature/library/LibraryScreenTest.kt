package io.github.goldggs.foliumnotes.feature.library

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntil
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.data.FileLibraryRepository
import io.github.goldggs.foliumnotes.core.data.SharedLibraryPreferences
import io.github.goldggs.foliumnotes.core.model.NodeId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

/**
 * Library screen on a device. Each test owns its own library folder and index database, so no test depends
 * on what another test left behind.
 */
class LibraryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val testId = UUID.randomUUID().toString()
    private val root = File(context.cacheDir, "library-ui-$testId")
    private val dbName = "library-ui-$testId.db"
    private val repository = FileLibraryRepository(context, root, dbName)
    private var opened: NodeId? = null

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
        root.deleteRecursively()
    }

    private fun showLibrary() {
        compose.setContent {
            val viewModel = remember { LibraryViewModel(repository, SharedLibraryPreferences(context)) }
            LibraryScreen(viewModel = viewModel, onOpenNote = { opened = it })
        }
    }

    private fun text(id: Int): String = context.getString(id)

    @Test
    fun emptyLibraryShowsOneSentenceAndTheActions() {
        showLibrary()

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.library_empty_message)))
        compose.onNodeWithText(text(R.string.library_empty_message)).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.action_new_folder)).onFirst().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_import_pdf)).assertIsDisplayed()
    }

    @Test
    fun openingAFolderShowsItsContentsAndUpReturnsToTheRoot() {
        runBlocking {
            val folder = repository.createFolder(null, "Biology").valueOrFail()
            repository.createNote(folder.id, "Cells").valueOrFail()
        }
        showLibrary()

        compose.waitUntilAtLeastOneExists(hasText("Biology"))
        compose.onAllNodesWithText("Biology").onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Cells"))

        val up = text(R.string.action_go_up)
        compose.onNodeWithContentDescription(up).assertIsDisplayed()
        compose.onNodeWithContentDescription(up).performClick()

        compose.waitUntilAtLeastOneExists(hasText("Biology"))
        compose.onAllNodesWithText("Cells").assertCountEquals(0)
    }

    @Test
    fun tappingANoteRequestsItsOpen() {
        val note = runBlocking { repository.createNote(null, "Lab notes").valueOrFail() }
        showLibrary()

        compose.waitUntilAtLeastOneExists(hasText("Lab notes"))
        compose.onAllNodesWithText("Lab notes").onFirst().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { opened == note.id }

        assertThat(opened).isEqualTo(note.id)
    }

    private fun <T> Outcome<T>.valueOrFail(): T {
        check(this is Outcome.Success) { "Expected success but was $this" }
        return value
    }
}
