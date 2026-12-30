package io.github.ianthella.foliumnotes.core.update

import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val payload = "fake apk bytes".toByteArray()
    private val goodHash = sha256Hex(payload)
    private val installed = PackageFacts(versionCode = 10, signerSha256 = "our-signer")

    private fun manifest(
        code: Int,
        sha: String = goodHash,
    ) = UpdateManifest(code, "1.$code.0", sha, 29, "2026-12-01")

    private fun json(m: UpdateManifest): String =
        """{"versionCode":${m.versionCode},"versionName":"${m.versionName}",""" +
            """"apkSha256":"${m.apkSha256}","minSdk":${m.minSdk},"releasedAt":"${m.releasedAt}"}"""

    private fun repository(
        http: FakeUpdateHttp,
        inspector: FakeApkInspector,
        dismiss: FakeDismissStore,
    ) = UpdateRepository(http, inspector, dismiss, UpdatesFolder(File(folder.root, "updates")))

    private fun file(): File = File(folder.root, "updates/FoliumNotes.apk")

    @Test
    fun aLaunchCheckOffersANewerVersion() =
        runTest {
            val http = FakeUpdateHttp().apply { text = json(manifest(11)) }
            val repo = repository(http, FakeApkInspector(installed, installed), FakeDismissStore())
            repo.checkOnLaunch()
            assertThat(repo.state.value).isEqualTo(UpdateState.Available(manifest(11)))
        }

    @Test
    fun anOfflineLaunchCheckReportsAFailureAndChangesNothingElse() =
        runTest {
            val repo = repository(FakeUpdateHttp(), FakeApkInspector(installed, installed), FakeDismissStore())
            repo.checkOnLaunch()
            assertThat(repo.state.value).isEqualTo(UpdateState.CheckFailed(manual = false))
        }

    @Test
    fun notNowHidesTheSameVersionOnLaterLaunches() =
        runTest {
            val http = FakeUpdateHttp().apply { text = json(manifest(11)) }
            val dismiss = FakeDismissStore()
            val first = repository(http, FakeApkInspector(installed, installed), dismiss)
            first.checkOnLaunch()
            first.dismiss(manifest(11))
            val relaunch = repository(http, FakeApkInspector(installed, installed), dismiss)
            relaunch.checkOnLaunch()
            assertThat(relaunch.state.value).isEqualTo(UpdateState.Idle)
        }

    @Test
    fun aNewerVersionAfterNotNowPromptsAgain() =
        runTest {
            val http = FakeUpdateHttp().apply { text = json(manifest(12)) }
            val repo = repository(http, FakeApkInspector(installed, installed), FakeDismissStore(code = 11))
            repo.checkOnLaunch()
            assertThat(repo.state.value).isEqualTo(UpdateState.Available(manifest(12)))
        }

    @Test
    fun aManualCheckOffersTheDismissedVersionAgain() =
        runTest {
            val http = FakeUpdateHttp().apply { text = json(manifest(11)) }
            val repo = repository(http, FakeApkInspector(installed, installed), FakeDismissStore(code = 11))
            repo.checkNow()
            assertThat(repo.state.value).isEqualTo(UpdateState.Available(manifest(11)))
        }

    @Test
    fun aManualCheckOnTheSameVersionSaysUpToDate() =
        runTest {
            val http = FakeUpdateHttp().apply { text = json(manifest(10)) }
            val repo = repository(http, FakeApkInspector(installed, installed), FakeDismissStore())
            repo.checkNow()
            assertThat(repo.state.value).isEqualTo(UpdateState.UpToDate)
        }

    @Test
    fun aManualCheckWhileOfflineReportsAFailure() =
        runTest {
            val repo = repository(FakeUpdateHttp(), FakeApkInspector(installed, installed), FakeDismissStore())
            repo.checkNow()
            assertThat(repo.state.value).isEqualTo(UpdateState.CheckFailed(manual = true))
        }

    @Test
    fun aVerifiedDownloadIsReadyToInstall() =
        runTest {
            val http = FakeUpdateHttp().apply { this.apk = payload }
            val repo = repository(http, FakeApkInspector(installed, PackageFacts(11, "our-signer")), FakeDismissStore())
            repo.download(manifest(11))
            assertThat(repo.state.value).isEqualTo(UpdateState.ReadyToInstall(file()))
            assertThat(file().exists()).isTrue()
        }

    @Test
    fun aHashMismatchIsRefusedAndTheFileIsDeleted() =
        runTest {
            val http = FakeUpdateHttp().apply { this.apk = payload }
            val bad = manifest(11, sha = "0".repeat(64))
            val repo = repository(http, FakeApkInspector(installed, PackageFacts(11, "our-signer")), FakeDismissStore())
            repo.download(bad)
            assertThat(repo.state.value).isEqualTo(UpdateState.Refused(UpdateRefusal.HASH_MISMATCH))
            assertThat(file().exists()).isFalse()
        }

    @Test
    fun aDifferentSignerIsRefused() =
        runTest {
            val http = FakeUpdateHttp().apply { this.apk = payload }
            val inspector = FakeApkInspector(installed, PackageFacts(11, "someone-else"))
            val repo = repository(http, inspector, FakeDismissStore())
            repo.download(manifest(11))
            assertThat(repo.state.value).isEqualTo(UpdateState.Refused(UpdateRefusal.SIGNER_MISMATCH))
            assertThat(file().exists()).isFalse()
        }

    @Test
    fun aFailedDownloadIsRefusedWithAPlainReason() =
        runTest {
            val repo = repository(FakeUpdateHttp(), FakeApkInspector(installed, installed), FakeDismissStore())
            repo.download(manifest(11))
            assertThat(repo.state.value).isEqualTo(UpdateState.Refused(UpdateRefusal.DOWNLOAD_FAILED))
        }

    @Test
    fun withoutInstallPermissionTheStateWaitsUntilItIsGranted() =
        runTest {
            val http = FakeUpdateHttp().apply { this.apk = payload }
            val inspector = FakeApkInspector(installed, PackageFacts(11, "our-signer"), canInstall = false)
            val repo = repository(http, inspector, FakeDismissStore())
            repo.download(manifest(11))
            assertThat(repo.state.value).isEqualTo(UpdateState.NeedsInstallPermission(file()))
            repo.continueInstall()
            assertThat(repo.state.value).isEqualTo(UpdateState.NeedsInstallPermission(file()))
            inspector.canInstall = true
            repo.continueInstall()
            assertThat(repo.state.value).isEqualTo(UpdateState.ReadyToInstall(file()))
        }
}
