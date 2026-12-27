package io.github.goldggs.foliumnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import io.github.goldggs.foliumnotes.core.designsystem.FoliumTheme
import io.github.goldggs.foliumnotes.feature.editor.EditorScreen
import io.github.goldggs.foliumnotes.feature.library.LibraryScreen

/**
 * Single activity host. The library is the start screen. Opening a note shows its editor, and system back
 * returns to the library. Route contracts live in core:navigation.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FoliumTheme {
                var openedNoteId by rememberSaveable { mutableStateOf<String?>(null) }
                val noteId = openedNoteId
                if (noteId == null) {
                    LibraryScreen(onOpenNote = { openedNoteId = it.value })
                } else {
                    EditorScreen(noteId = noteId, onBack = { openedNoteId = null })
                }
            }
        }
    }
}
