package io.github.ianthella.foliumnotes

import android.app.Application
import android.os.Build
import dagger.hilt.android.HiltAndroidApp
import io.github.ianthella.foliumnotes.core.data.CrashTraceStore
import javax.inject.Inject

/**
 * Application entry point. Holds the dependency wiring and the crash hook: an uncaught crash is saved on the device
 * for the crash notice on the next launch, then the previous handler runs as usual. Nothing is sent from here.
 */
@HiltAndroidApp
class FoliumNotesApp : Application() {
    @Inject
    lateinit var crashTraces: CrashTraceStore

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { crashTraces.save(crashTrace(thread.name, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun crashTrace(
        threadName: String,
        error: Throwable,
    ): String =
        buildString {
            appendLine("Thread: $threadName")
            appendLine("Android API level: ${Build.VERSION.SDK_INT}")
            append(error.stackTraceToString())
        }
}
