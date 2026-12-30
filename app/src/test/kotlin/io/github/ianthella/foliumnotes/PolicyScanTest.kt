package io.github.ianthella.foliumnotes

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * Source-level policy checks (spec 11 and 12). They read every main source file in the repository, so a new
 * background job or a new network host fails CI until the policy is changed on purpose.
 * Unit tests run with the app module as the working directory, so the repository root is one level up.
 */
class PolicyScanTest {
    private val repoRoot = File("..").canonicalFile

    private val mainSources: List<File> by lazy {
        repoRoot
            .walkTopDown()
            .onEnter { dir -> dir.name !in skippedDirs }
            .filter { file -> file.isFile && file.extension in setOf("kt", "java", "xml") }
            .filter { file -> file.path.contains("${File.separator}src${File.separator}main${File.separator}") }
            .toList()
    }

    /** Hosts the app may contact. Keep this in step with network_security_config.xml (spec 11). */
    private val allowedHosts =
        setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "foliumnotes-relay.goldlol745.workers.dev",
        )

    @Test
    fun noBackgroundWorkIsScheduled() {
        // Spec 12: no wake locks, no background services, no scheduled work.
        val banned =
            listOf(
                "androidx.work",
                "WorkManager",
                "AlarmManager",
                "JobScheduler",
                "JobService",
                "startForeground",
                "ForegroundService",
                "newWakeLock",
                "android.app.Service",
                "IntentService",
            )
        val hits =
            mainSources.flatMap { file ->
                val text = file.readText()
                banned.filter { text.contains(it) }.map { "${file.relativeTo(repoRoot)}: $it" }
            }
        assertThat(hits).isEmpty()
    }

    @Test
    fun everyHostInTheSourceIsAllowed() {
        val urlPattern = Regex("""https?://([A-Za-z0-9.\-]+)""")
        val hosts =
            mainSources.flatMap { file ->
                urlPattern.findAll(file.readText()).map { match -> match.groupValues[1] to file }.toList()
            }
        val unexpected =
            hosts
                .filter { (host, _) -> host !in allowedHosts && host !in namespaceHosts }
                .map { (host, file) -> "$host in ${file.relativeTo(repoRoot)}" }
        assertThat(unexpected).isEmpty()
    }

    @Test
    fun cleartextHttpIsNotUsed() {
        val hits =
            mainSources
                .filter { file ->
                    file.readLines().any { line ->
                        line.contains("http://") && namespaceHosts.none { line.contains(it) }
                    }
                }.map { it.relativeTo(repoRoot).path }
        assertThat(hits).isEmpty()
    }

    @Test
    fun networkSecurityConfigListsTheAllowedHostsAndDeniesCleartext() {
        val config = File(repoRoot, "app/src/main/res/xml/network_security_config.xml").readText()
        assertThat(config).contains("cleartextTrafficPermitted=\"false\"")
        for (host in allowedHosts) {
            assertThat(config).contains(">$host<")
        }
    }

    private companion object {
        // XML namespace identifiers look like URLs but are never requested over the network.
        val namespaceHosts = setOf("schemas.android.com")
        val skippedDirs = setOf("build", ".gradle", ".git", "node_modules", "dist", "out", ".idea")
    }
}
