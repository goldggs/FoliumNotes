package io.github.ianthella.foliumnotes.core.update

import io.github.ianthella.foliumnotes.core.common.Endpoints
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

private const val APK_FILE_NAME = "FoliumNotes.apk"
private const val MAX_APK_BYTES = 200L * 1024 * 1024

/**
 * Checks for a newer release, downloads it, and verifies it before the system installer is offered (spec 8).
 * Offline use is never affected: a failed check only changes [state].
 */
@Singleton
public class UpdateRepository
    @Inject
    constructor(
        private val http: UpdateHttp,
        private val inspector: ApkInspector,
        private val dismissStore: UpdateDismissStore,
        private val folder: UpdatesFolder,
    ) {
        private val mutableState = MutableStateFlow<UpdateState>(UpdateState.Idle)

        /** The current state. Collect it to show the prompt or the Settings status. */
        public val state: StateFlow<UpdateState> = mutableState.asStateFlow()

        private val launchChecked = AtomicBoolean(false)

        /** Checks once per process, when the app opens. Later calls do nothing. */
        public suspend fun checkOnLaunch() {
            if (launchChecked.compareAndSet(false, true)) check(manual = false)
        }

        /** A manual check from Settings. Always reports a result. */
        public suspend fun checkNow() {
            check(manual = true)
        }

        /** The user chose "Not now". Launch checks stay quiet until a newer version than this one appears. */
        public fun dismiss(manifest: UpdateManifest) {
            dismissStore.dismiss(manifest.versionCode)
            mutableState.value = UpdateState.Idle
        }

        /** Clears a message or a finished step, so the screen returns to normal. */
        public fun acknowledge() {
            mutableState.value = UpdateState.Idle
        }

        /** Called when the user returns from the install-permission setting. Moves on if the permission is granted. */
        public fun continueInstall() {
            val current = mutableState.value
            if (current is UpdateState.NeedsInstallPermission && inspector.canInstallPackages()) {
                mutableState.value = UpdateState.ReadyToInstall(current.file)
            }
        }

        /**
         * Downloads the APK for [manifest] and verifies it. Ends in [UpdateState.ReadyToInstall],
         * [UpdateState.NeedsInstallPermission], or [UpdateState.Refused]. A refused file is deleted.
         */
        public suspend fun download(manifest: UpdateManifest) {
            mutableState.value = UpdateState.Downloading(manifest)
            folder.root.mkdirs()
            val target = File(folder.root, APK_FILE_NAME)
            val refusal = fetchAndVerify(manifest, target)
            if (refusal != null) {
                target.delete()
                mutableState.value = UpdateState.Refused(refusal)
            } else {
                mutableState.value =
                    if (inspector.canInstallPackages()) {
                        UpdateState.ReadyToInstall(target)
                    } else {
                        UpdateState.NeedsInstallPermission(target)
                    }
            }
        }

        private suspend fun check(manual: Boolean) {
            mutableState.value = UpdateState.Checking
            val installed = inspector.installed()?.versionCode
            val manifest = fetchManifest()
            mutableState.value =
                if (manifest == null || installed == null) {
                    UpdateState.CheckFailed(manual)
                } else {
                    decide(manifest, installed, manual)
                }
        }

        private fun decide(
            manifest: UpdateManifest,
            installed: Int,
            manual: Boolean,
        ): UpdateState =
            when {
                manual && UpdatePolicy.isNewer(manifest, installed) -> UpdateState.Available(manifest)
                manual -> UpdateState.UpToDate
                UpdatePolicy.promptOnLaunch(manifest, installed, dismissStore.dismissedVersionCode()) ->
                    UpdateState.Available(manifest)
                else -> UpdateState.Idle
            }

        // Offline or a bad response is an expected state, shown as a failed check, so the error is not rethrown.
        @Suppress("SwallowedException")
        private suspend fun fetchManifest(): UpdateManifest? =
            try {
                parseUpdateManifest(http.fetchText(Endpoints.UPDATE_VERSION_URL))
            } catch (error: IOException) {
                null
            }

        // A failed download is an expected state, reported as a plain refusal, so the error is not rethrown.
        @Suppress("SwallowedException")
        private suspend fun fetchAndVerify(
            manifest: UpdateManifest,
            target: File,
        ): UpdateRefusal? =
            try {
                http.fetchFile(Endpoints.UPDATE_APK_URL, target, MAX_APK_BYTES)
                withContext(Dispatchers.IO) {
                    UpdateVerifier.verify(
                        manifest = manifest,
                        fileSha256 = sha256Hex(target),
                        archive = inspector.archive(target),
                        installed = inspector.installed(),
                        deviceSdk = inspector.deviceSdk(),
                    )
                }
            } catch (error: IOException) {
                UpdateRefusal.DOWNLOAD_FAILED
            }
    }
