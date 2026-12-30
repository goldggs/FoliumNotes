package io.github.ianthella.foliumnotes.feature.feedback

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** The fallback when sending fails: the same text as a plain text file, shared through the system share sheet. */
internal object FeedbackShare {
    private const val AUTHORITY = "io.github.ianthella.foliumnotes.feedback"
    private const val FOLDER = "feedback"
    private const val FILE_NAME = "FoliumNotes-report.txt"

    /** Writes [text] to the cache folder and opens the share sheet with it. Needs no network. */
    fun share(
        context: Context,
        text: String,
        chooserTitle: String,
    ) {
        val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
        val file = File(folder, FILE_NAME).apply { writeText(text, Charsets.UTF_8) }
        val uri = FileProvider.getUriForFile(context, AUTHORITY, file)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }
}
