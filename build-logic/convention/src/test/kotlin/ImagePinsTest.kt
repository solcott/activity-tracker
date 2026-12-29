import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome

class ImagePinsTest {
    private val digest = "a".repeat(64)
    private val other = "b".repeat(64)

    private val projectDir: File =
        createTempDirectory("image-pins").toFile().apply {
            resolve("settings.gradle.kts")
                .writeText(
                    """
                    rootProject.name = "image-pins-test"
                    buildCache { local { directory = file("build-cache") } }
                    """
                        .trimIndent(),
                )
            // Any convention plugin puts the build logic's task classes on the script's classpath.
            resolve("build.gradle.kts")
                .writeText(
                    """
                    plugins { id("activitytracker.native.oauth") }

                    tasks.register<CheckSameImagePin>("checkPin") {
                        image.set("postgres")
                        files.from("compose.yaml", "backup.Dockerfile")
                        marker.set(layout.buildDirectory.file("checkPin/ok"))
                    }
                    """
                        .trimIndent(),
                )
        }

    @AfterTest
    fun cleanUp() {
        projectDir.deleteRecursively()
    }

    @Test
    fun `comments don't pin, and another image ending in the name isn't it`() {
        val files = mapOf("a" to "# postgres@sha256:$other\nFROM timescale/postgres:17@sha256:$other\nFROM postgres:17@sha256:$digest\n")

        assertEquals(emptyList(), imagePinFindings("postgres", files))
    }

    @Test
    fun `a file without a digest is named`() {
        assertEquals(
            listOf("a doesn't run postgres by digest"),
            imagePinFindings("postgres", mapOf("a" to "FROM postgres:17\n", "b" to "FROM postgres:17@sha256:$digest\n")),
        )
    }

    @Test
    fun `matching pins pass, restored from the build cache after a clean`() {
        write(compose = digest, dockerfile = digest)

        assertEquals(TaskOutcome.SUCCESS, runner().build().task(":checkPin")?.outcome)
        assertEquals(TaskOutcome.UP_TO_DATE, runner().build().task(":checkPin")?.outcome)

        projectDir.resolve("build").deleteRecursively()
        assertEquals(TaskOutcome.FROM_CACHE, runner().build().task(":checkPin")?.outcome)
    }

    @Test
    fun `differing pins fail, naming each file's`() {
        write(compose = digest, dockerfile = other)

        val output = runner().buildAndFail().output

        assertContains(output, "compose.yaml runs postgres:17-alpine@sha256:$digest")
        assertContains(output, "backup.Dockerfile runs postgres:17-alpine@sha256:$other")
    }

    private fun write(compose: String, dockerfile: String) {
        projectDir.resolve("compose.yaml").writeText("x-postgres-image: &postgres-image postgres:17-alpine@sha256:$compose\n")
        projectDir.resolve("backup.Dockerfile").writeText("FROM postgres:17-alpine@sha256:$dockerfile\n")
    }

    private fun runner(): GradleRunner =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("checkPin", "--build-cache", "--configuration-cache")
}
