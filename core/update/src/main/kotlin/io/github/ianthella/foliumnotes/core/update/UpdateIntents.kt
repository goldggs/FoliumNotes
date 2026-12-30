package io.github.ianthella.foliumnotes.core.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

/** An intent that hands [apk] to the system installer. The system then asks the user to confirm the install. */
public fun installIntent(
    context: Context,
    apk: File,
): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
    return Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, APK_MIME_TYPE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
}

/** Opens the Android setting where this app is allowed to install packages. */
public fun installPermissionIntent(context: Context): Intent =
    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
