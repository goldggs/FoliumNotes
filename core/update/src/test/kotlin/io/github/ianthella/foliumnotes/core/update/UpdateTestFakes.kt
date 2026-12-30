package io.github.ianthella.foliumnotes.core.update

import java.io.File
import java.io.IOException

/** Serves canned responses. A null response behaves like being offline. */
internal class FakeUpdateHttp : UpdateHttp {
    var text: String? = null
    var apk: ByteArray? = null

    override suspend fun fetchText(url: String): String = text ?: throw IOException("offline")

    override suspend fun fetchFile(
        url: String,
        target: File,
        maxBytes: Long,
    ) {
        val bytes = apk ?: throw IOException("offline")
        target.writeBytes(bytes)
    }
}

/** Reports fixed package facts. */
internal class FakeApkInspector(
    private val installedFacts: PackageFacts?,
    private val archiveFacts: PackageFacts?,
    var canInstall: Boolean = true,
) : ApkInspector {
    override fun installed(): PackageFacts? = installedFacts

    override fun archive(file: File): PackageFacts? = archiveFacts

    override fun canInstallPackages(): Boolean = canInstall

    override fun deviceSdk(): Int = DEVICE_SDK

    private companion object {
        const val DEVICE_SDK = 34
    }
}

/** Keeps the dismissed version code in memory. */
internal class FakeDismissStore(
    private var code: Int = 0,
) : UpdateDismissStore {
    override fun dismissedVersionCode(): Int = code

    override fun dismiss(versionCode: Int) {
        code = versionCode
    }
}
