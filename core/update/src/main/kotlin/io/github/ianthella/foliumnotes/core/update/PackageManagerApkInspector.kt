package io.github.ianthella.foliumnotes.core.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** [ApkInspector] on PackageManager. Certificates are compared by their SHA-256 digest. */
public class PackageManagerApkInspector
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : ApkInspector {
        private val packages: PackageManager = context.packageManager
        private val ownPackage: String = context.packageName

        // A missing package is an expected result here (null), not an error to report.
        @Suppress("SwallowedException")
        override fun installed(): PackageFacts? =
            try {
                facts(packages.getPackageInfo(ownPackage, PackageManager.GET_SIGNING_CERTIFICATES))
            } catch (error: PackageManager.NameNotFoundException) {
                null
            }

        override fun archive(file: File): PackageFacts? =
            packages.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNING_CERTIFICATES)?.let { facts(it) }

        override fun canInstallPackages(): Boolean = packages.canRequestPackageInstalls()

        override fun deviceSdk(): Int = Build.VERSION.SDK_INT

        private fun facts(info: PackageInfo): PackageFacts =
            PackageFacts(
                versionCode = info.longVersionCode.toInt(),
                signerSha256 = signer(info.signingInfo),
            )

        private fun signer(info: SigningInfo?): String? =
            info?.apkContentsSigners?.firstOrNull()?.toByteArray()?.let { sha256Hex(it) }
    }
