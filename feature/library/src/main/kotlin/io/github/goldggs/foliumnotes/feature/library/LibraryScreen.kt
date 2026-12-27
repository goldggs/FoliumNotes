package io.github.goldggs.foliumnotes.feature.library

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.goldggs.foliumnotes.core.designsystem.EmptyState
import kotlinx.coroutines.launch

/**
 * Library screen. Until the storage layer lands, it always shows the empty state.
 * Both actions state plainly that they are not available yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun LibraryScreen(state: LibraryState = LibraryState.Empty(folderName = null)) {
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notAvailable = stringResource(R.string.not_available_yet)

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.library_title)) })
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (state) {
            LibraryState.Loading -> {
                Text(text = "", modifier = modifier)
            }

            is LibraryState.Empty -> {
                EmptyState(
                    message = stringResource(R.string.library_empty_message),
                    primaryLabel = stringResource(R.string.action_new_folder),
                    onPrimary = { scope.launch { snackbarHost.showSnackbar(notAvailable) } },
                    secondaryLabel = stringResource(R.string.action_import_pdf),
                    onSecondary = { scope.launch { snackbarHost.showSnackbar(notAvailable) } },
                )
            }

            is LibraryState.Content -> {
                Text(text = "", modifier = modifier)
            }

            is LibraryState.Error -> {
                Text(text = "", modifier = modifier)
            }
        }
    }
}
