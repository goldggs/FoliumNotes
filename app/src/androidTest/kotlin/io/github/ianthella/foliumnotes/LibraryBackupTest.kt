package io.github.ianthella.foliumnotes

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.EntryPointAccessors
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.data.LibraryRepository
import io.github.ianthella.foliumnotes.feature.library.R as LibraryR
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.File
import java.util.UUID

/**
 * Backup export and import from the library screen. The system file pickers are answered by Espresso intent stubs
 * that return a file in the app cache. The menus, the launchers, the result messages, and the new folder all run for
 * real.
 */
class LibraryBackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val tag = UUID.randomUUID().toString().take(TAG_LENGTH)
    private val folderName = "Backup $tag"
    private val backupFile = File(context.cacheDir, "$folderName.fnbackup")
    private val repository: LibraryRepository =
        EntryPointAccessors
            .fromApplication(context.applicationContext, LibraryTestAccess::class.java)
            .libraryRepository()

    /** The folder and the PDF note inside it. They exist before the activity starts, so the list shows them. */
    private var seededNoteTitle: String = ""

    /** Folders that existed before this test. Anything else the test adds is removed afterwards. */
    private var foldersBefore: Set<String> = emptySet()

    private val seed =
        object : ExternalResource() {
            override fun before() {
                runBlocking {
                    foldersBefore = (repository.allFolders() as Outcome.Success).value.map { it.id.value }.toSet()
                    val folder = (repository.createFolder(null, folderName) as Outcome.Success).value
                    val fixture = copyFixture("pages200.pdf", File(context.cacheDir, "seed-$tag"))
                    val note = (repository.importPdf(folder.id, Uri.fromFile(fixture)) as Outcome.Success).value
                    seededNoteTitle = note.title
                }
            }

            override fun after() {
                runBlocking {
                    val folders = (repository.allFolders() as Outcome.Success).value
                    folders.filter { it.id.value !in foldersBefore }.forEach { repository.deleteFolder(it.id) }
                }
                backupFile.delete()
            }
        }

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(seed).around(IntentsRule()).around(compose)

    private fun libraryText(
        id: Int,
        vararg args: Any,
    ): String = context.getString(id, *args)

    /** Makes the next system picker for [action] return [file], as if the user had chosen it. */
    private fun answerPicker(
        action: String,
        file: File,
    ) {
        val result = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        Intents.intending(hasAction(action)).respondWith(result)
    }

    private fun scrollTo(title: String) {
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(title))
    }

    @Test
    fun aFolderBackupExportsAndImportsBackAsANewFolderBesideTheOriginal() {
        // Export the folder from its row menu. The saved message names the file.
        scrollTo(folderName)
        compose.onNodeWithContentDescription(libraryText(LibraryR.string.entry_more_actions, folderName)).performClick()
        answerPicker(Intent.ACTION_CREATE_DOCUMENT, backupFile)
        compose.onNodeWithText(libraryText(LibraryR.string.action_export_backup)).performClick()
        compose.waitUntilAtLeastOneExists(
            hasText(libraryText(LibraryR.string.backup_saved, backupFile.name)),
            LOAD_MS,
        )
        assertThat(backupFile.readBytes().copyOf(ZIP_MAGIC.length).decodeToString()).isEqualTo(ZIP_MAGIC)

        // Import the same file from the top bar menu. The restored folder gets a number, so the original stays.
        answerPicker(Intent.ACTION_OPEN_DOCUMENT, backupFile)
        compose.onNodeWithContentDescription(libraryText(LibraryR.string.action_more_options)).performClick()
        compose.onNodeWithText(libraryText(LibraryR.string.action_import_backup)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(libraryText(LibraryR.string.backup_restored)), LOAD_MS)

        val copyName = "$folderName (2)"
        scrollTo(copyName)
        compose.onAllNodesWithText(folderName).assertCountEquals(1)
        compose.onAllNodesWithText(copyName).assertCountEquals(1)

        // The new folder is a wrapper (D75) that holds the exported folder, which holds the same PDF note.
        compose.onAllNodesWithText(copyName).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText(folderName), LOAD_MS)
        compose.onAllNodesWithText(folderName).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText(seededNoteTitle), LOAD_MS)
    }

    private companion object {
        const val LOAD_MS = 20_000L
        const val TAG_LENGTH = 8
        const val ZIP_MAGIC = "PK"
    }
}
