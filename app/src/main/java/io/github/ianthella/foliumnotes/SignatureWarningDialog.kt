package io.github.ianthella.foliumnotes

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** A plain warning that does not block any screen or offline use (spec 11). */
@Composable
fun SignatureWarningDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.signature_warning_title)) },
        text = { Text(stringResource(R.string.signature_warning_body)) },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onDismiss) {
                Text(stringResource(R.string.signature_warning_ok))
            }
        },
    )
}
