package io.github.ianthella.foliumnotes.core.update

import java.io.File

/** Reads the facts the update check needs from the installed app and from a downloaded APK file. */
public interface ApkInspector {
    /** The installed build's version code and signing certificate, or null when they cannot be read. */
    public fun installed(): PackageFacts?

    /** The version code and signing certificate of [file], or null when the file is not a readable APK. */
    public fun archive(file: File): PackageFacts?

    /** Whether this app may hand an APK to the system installer right now. */
    public fun canInstallPackages(): Boolean

    /** The Android API level of this device. */
    public fun deviceSdk(): Int
}
