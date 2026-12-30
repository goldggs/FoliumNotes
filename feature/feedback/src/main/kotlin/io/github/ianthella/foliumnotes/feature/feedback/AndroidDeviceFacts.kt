package io.github.ianthella.foliumnotes.feature.feedback

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import androidx.core.content.pm.PackageInfoCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStreamReader
import javax.inject.Inject

/** Reads the device facts from Android. Nothing here is sent by itself; the composer decides what to include. */
public class AndroidDeviceFacts
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : DeviceFactsSource {
        private val appContext: Context = context.applicationContext

        override fun appVersion(): String {
            val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            return "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
        }

        override fun androidVersion(): String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

        override fun device(): String = "${Build.MANUFACTURER} ${Build.MODEL}"

        override fun screen(): String {
            val metrics = appContext.resources.displayMetrics
            return "${metrics.widthPixels} x ${metrics.heightPixels} px, ${metrics.densityDpi} dpi"
        }

        override fun freeStorage(): String {
            val gigabytes = StatFs(Environment.getDataDirectory().path).availableBytes / BYTES_PER_GIGABYTE
            return "$gigabytes to ${gigabytes + 1} GB"
        }

        override fun appRoots(): List<String> = listOf(appContext.dataDir.path)

        /** Reads this process's own log through logcat. Reading the own process log needs no permission. */
        override fun recentLogLines(): List<String> =
            runCatching {
                val process =
                    ProcessBuilder(
                        "logcat",
                        "-d",
                        "-t",
                        ReportText.LOG_LINE_LIMIT.toString(),
                        "--pid",
                        Process.myPid().toString(),
                    ).redirectErrorStream(true).start()
                InputStreamReader(process.inputStream, Charsets.UTF_8).useLines { lines -> lines.toList() }
            }.getOrDefault(emptyList())

        private companion object {
            const val BYTES_PER_GIGABYTE: Long = 1024L * 1024L * 1024L
        }
    }
