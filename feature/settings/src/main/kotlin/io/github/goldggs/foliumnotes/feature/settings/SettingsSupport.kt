package io.github.goldggs.foliumnotes.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

internal const val OCTET_STREAM: String = "application/octet-stream"

/** The licenses page: the third-party notices and the full text of the bundled font licence. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LicensesContent(
    apache: String,
    ofl: String,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.licenses_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(stringResource(R.string.licenses_apache), modifier = Modifier.padding(vertical = 8.dp))
            Text(text = apache, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.licenses_ofl), modifier = Modifier.padding(vertical = 8.dp))
            Text(text = ofl, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

internal fun appInfo(context: Context): AppInfo {
    val unknown = context.getString(R.string.unknown_value)
    val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    return AppInfo(
        versionName = info?.versionName ?: unknown,
        build = info?.longVersionCode?.toString() ?: unknown,
    )
}

internal fun readRaw(
    context: Context,
    resource: Int,
): String =
    runCatching {
        context.resources.openRawResource(resource).bufferedReader().use { it.readText() }
    }.getOrDefault("")

internal fun openUrl(
    context: Context,
    url: String,
) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching { context.startActivity(intent) }
}

internal fun openSaved(
    context: Context,
    uri: Uri,
) {
    val intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, OCTET_STREAM)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(intent) }
}
