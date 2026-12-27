package io.github.goldggs.foliumnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.goldggs.foliumnotes.core.designsystem.FoliumTheme
import io.github.goldggs.foliumnotes.feature.library.LibraryScreen

/** Single activity host. Navigation contracts live in core:navigation. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FoliumTheme {
                LibraryScreen()
            }
        }
    }
}
