import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import org.gradle.testkit.runner.GradleRunner

/** What `fastCheck` runs of `check`, in a JVM module with the quality plugin. The KMP and Compose cases are in those plugins' tests. */
class FastCheckTest {
    private val projectDir: File =
        createTempDirectory("fast-check").toFile().apply {
            resolve("settings.gradle.kts")
                .writeText(
                    """
                    rootProject.name = "fast-check-test"
                    dependencyResolutionManagement { repositories { mavenCentral() } }
                    """
                        .trimIndent(),
                )
            resolve("gradle").mkdirs()
            resolve("gradle/libs.versions.toml")
                .writeText(
                    """
                    [libraries]
                    compose-rules-detekt = { module = "io.nlopez.compose.rules:detekt", version = "$composeRulesVersion" }
                    """
                        .trimIndent(),
                )
            addDetektConfig()
            addDetektRulesStub()
            resolve("build.gradle.kts")
                .writeText(
                    """
                    plugins {
                        kotlin("jvm")
                        id("activitytracker.quality")
                    }

                    addToCheck(tasks.register("quickProbe"))
                    addToFullCheck(tasks.register("slowProbe"))
                    """
                        .trimIndent(),
                )
        }

    @AfterTest
    fun cleanUp() {
        projectDir.deleteRecursively()
    }

    @Test
    fun `fastCheck runs the module's tests, formatting, detekt and its other checks`() {
        val output = dryRun(FAST_CHECK_TASK_NAME)

        listOf("test", "ktfmtCheck", "checkSortDependencies", "detektAll", "detektMain", "checkModuleBoundaries", "quickProbe").forEach {
            assertContains(output, ":$it SKIPPED")
        }
    }

    @Test
    fun `a task added to the full check only is not in fastCheck`() {
        assertFalse(":slowProbe SKIPPED" in dryRun(FAST_CHECK_TASK_NAME))

        val check = dryRun("check")
        assertContains(check, ":slowProbe SKIPPED")
        assertContains(check, ":quickProbe SKIPPED")
    }

    @Test
    fun `check runs everything fastCheck does`() {
        val check = tasks(dryRun("check"))
        val onlyFast = tasks(dryRun(FAST_CHECK_TASK_NAME)) - check - ":$FAST_CHECK_TASK_NAME"

        assertFalse(onlyFast.any(), "fastCheck runs what check doesn't: $onlyFast")
    }

    private fun tasks(output: String): Set<String> =
        output.lineSequence().filter { it.endsWith(" SKIPPED") }.map { it.removeSuffix(" SKIPPED") }.toSet()

    private fun dryRun(task: String): String =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(task, "--dry-run", "--configuration-cache")
            .build()
            .output
}
