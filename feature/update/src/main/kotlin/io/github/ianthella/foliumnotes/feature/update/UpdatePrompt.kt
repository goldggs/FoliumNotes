package io.github.ianthella.foliumnotes.feature.update

import android.widget.Toast
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.ianthella.foliumnotes.core.update.UpdateManifest
import io.github.ianthella.foliumnotes.core.update.UpdateRefusal
import io.github.ianthella.foliumnotes.core.update.UpdateState
import io.github.ianthella.foliumnotes.core.update.installIntent
import io.github.ianthella.foliumnotes.core.update.installPermissionIntent

/**
 * The update prompt. Place it once at the root of the app. It checks once per launch and shows the prompt, the
 * download progress, or a plain refusal. Nothing is installed without the user's Install tap, and Android always
 * asks the user to confirm the install itself.
 */
@Composable
public fun UpdatePrompt(viewModel: UpdateViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val couldNotCheck = stringResource(R.string.update_could_not_check)
    LaunchedEffect(Unit) { viewModel.checkOnLaunch() }
    LaunchedEffect(state) {
        val current = state
        if (current is UpdateState.CheckFailed && !current.manual) {
            Toast.makeText(context, couldNotCheck, Toast.LENGTH_SHORT).show()
            viewModel.acknowledge()
        }
    }
    ResumeEffect { viewModel.continueInstall() }
    when (val current = state) {
        is UpdateState.Available ->
            AvailableDialog(
                manifest = current.manifest,
                onInstall = { viewModel.download(current.manifest) },
                onNotNow = { viewModel.dismiss(current.manifest) },
            )
        is UpdateState.Downloading -> DownloadingDialog(current.manifest)
        is UpdateState.Refused -> RefusedDialog(current.reason, onOk = viewModel::acknowledge)
        is UpdateState.NeedsInstallPermission ->
            PermissionDialog(
                onOpenSettings = { context.startActivity(installPermissionIntent(context)) },
                onNotNow = viewModel::acknowledge,
            )
        is UpdateState.ReadyToInstall -> {
            LaunchedEffect(current.file) {
                context.startActivity(installIntent(context, current.file))
                viewModel.acknowledge()
            }
        }
        UpdateState.Idle, UpdateState.Checking, UpdateState.UpToDate, is UpdateState.CheckFailed -> Unit
    }
}

/** Runs [onResume] each time the app comes back to the front. */
@Composable
private fun ResumeEffect(onResume: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latestOnResume = rememberUpdatedState(onResume)
    DisposableEffect(owner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) latestOnResume.value()
            }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun AvailableDialog(
    manifest: UpdateManifest,
    onInstall: () -> Unit,
    onNotNow: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onNotNow,
        title = { Text(stringResource(R.string.update_available_title, manifest.versionName)) },
        text = { Text(stringResource(R.string.update_available_body)) },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onInstall) {
                Text(stringResource(R.string.update_install))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onNotNow) {
                Text(stringResource(R.string.update_not_now))
            }
        },
    )
}

@Composable
private fun DownloadingDialog(manifest: UpdateManifest) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.update_downloading_title, manifest.versionName)) },
        text = { CircularProgressIndicator() },
        confirmButton = {},
    )
}

@Composable
private fun RefusedDialog(
    reason: UpdateRefusal,
    onOk: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onOk,
        title = { Text(stringResource(R.string.update_refused_title)) },
        text = { Text(stringResource(refusalText(reason))) },
        confirmButton = {
            TextButton(
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = onOk,
            ) { Text(stringResource(R.string.update_ok)) }
        },
    )
}

@Composable
private fun PermissionDialog(
    onOpenSettings: () -> Unit,
    onNotNow: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onNotNow,
        title = { Text(stringResource(R.string.update_permission_title)) },
        text = { Text(stringResource(R.string.update_permission_body)) },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onOpenSettings) {
                Text(stringResource(R.string.update_permission_open))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onNotNow) {
                Text(stringResource(R.string.update_not_now))
            }
        },
    )
}

private fun refusalText(reason: UpdateRefusal): Int =
    when (reason) {
        UpdateRefusal.DOWNLOAD_FAILED -> R.string.update_refused_download_failed
        UpdateRefusal.HASH_MISMATCH -> R.string.update_refused_hash
        UpdateRefusal.UNREADABLE_APK -> R.string.update_refused_unreadable
        UpdateRefusal.LISTING_MISMATCH -> R.string.update_refused_listing
        UpdateRefusal.SIGNER_MISMATCH -> R.string.update_refused_signer
        UpdateRefusal.NOT_NEWER -> R.string.update_refused_not_newer
        UpdateRefusal.NEEDS_NEWER_ANDROID -> R.string.update_refused_android
    }
