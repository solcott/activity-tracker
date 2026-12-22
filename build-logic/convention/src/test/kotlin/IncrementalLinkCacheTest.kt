import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner

class IncrementalLinkCacheTest {
    private val projectDir: File by lazy {
        createTempDirectory("incremental-link-cache").toFile().apply {
            resolve("settings.gradle.kts").writeText("rootProject.name = \"incremental-link-cache-test\"\n")
            // Stands in for the Kotlin plugin's link, which exists only in Xcode's build phase: it fails on a cache that holds a file no
            // module has any more, and leaves the cache as it was.
            resolve("build.gradle.kts")
                .writeText(
                    """
                    plugins {
                        base
                        id("activitytracker.swift.export")
                    }

                    abstract class Link : DefaultTask() {
                        @get:OutputDirectory abstract val cache: DirectoryProperty
                        @TaskAction
                        fun link() {
                            val files = cache.get().asFile
                            if (files.resolve("moved").exists()) throw GradleException("File moved is not found in cache")
                            files.resolve("module").mkdirs()
                        }
                    }
                    tasks.register<Link>("linkSwiftExportBinaryDebugStaticIosSimulatorArm64") {
                        cache.set(layout.buildDirectory.dir("kotlin-native-ic-cache"))
                        outputs.upToDateWhen { false }
                    }
                    """
                        .trimIndent(),
                )
        }
    }

    private val cache by lazy { projectDir.resolve("build/kotlin-native-ic-cache") }

    @AfterTest
    fun cleanUp() {
        projectDir.deleteRecursively()
    }

    private fun link(): GradleRunner =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("linkSwiftExportBinaryDebugStaticIosSimulatorArm64", "--configuration-cache")

    @Test
    fun `a link that fails on its cache succeeds when run again, and one that succeeded keeps it`() {
        link().build()
        val kept = cache.resolve("module/kept").apply { writeText("machine code") }
        link().build()
        assertTrue(kept.exists(), "a link after one that succeeded starts from its cache")

        cache.resolve("moved").writeText("")
        link().buildAndFail()
        assertTrue(kept.exists(), "the link that fails doesn't clear the cache itself")

        val again = link().build()
        assertTrue("linking from an empty incremental cache" in again.output)
        assertFalse(kept.exists())
        assertEquals(listOf("module"), cache.list().orEmpty().toList())

        assertFalse("empty incremental cache" in link().build().output, "the link after that is incremental again")
    }
}
