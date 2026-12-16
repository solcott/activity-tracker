import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome

/** skipWhenUnchanged over a task that, like AGP's screenshot suite, is never up to date and reads another task's output. */
class SkipUnchangedTest {
    private val projectDir: File =
        createTempDirectory("skip-unchanged").toFile().apply {
            resolve("settings.gradle.kts").writeText("rootProject.name = \"skip-unchanged-test\"\n")
            resolve("build.gradle.kts")
                .writeText(
                    """
                    plugins {
                        base
                        // Any of the build's plugins, for the classpath that holds skipWhenUnchanged.
                        id("activitytracker.ktfmt")
                    }

                    abstract class Prepare : DefaultTask() {
                        @get:InputFile abstract val raw: RegularFileProperty
                        @get:OutputFile abstract val prepared: RegularFileProperty

                        @TaskAction
                        fun prepare() {
                            prepared.get().asFile.writeText(raw.get().asFile.readText().trim())
                        }
                    }

                    abstract class Render : DefaultTask() {
                        @get:InputFile abstract val source: RegularFileProperty
                        @get:OutputFile abstract val rendered: RegularFileProperty

                        @TaskAction
                        fun render() {
                            val text = source.get().asFile.readText()
                            if (text == "broken") throw GradleException("can't render")
                            rendered.get().asFile.writeText(text)
                        }
                    }

                    val prepare = tasks.register<Prepare>("prepare") {
                        raw.set(layout.projectDirectory.file("raw.txt"))
                        prepared.set(layout.buildDirectory.file("prepared.txt"))
                    }
                    tasks.register<Render>("render") {
                        source.set(prepare.flatMap { it.prepared })
                        rendered.set(layout.buildDirectory.file("rendered.txt"))
                        outputs.upToDateWhen { false }
                    }
                    skipWhenUnchanged("render", "render.rerun", layout.projectDirectory.file("threshold.txt"))
                    """
                        .trimIndent(),
                )
            resolve("raw.txt").writeText("one\n")
            resolve("threshold.txt").writeText("1\n")
        }

    @AfterTest
    fun cleanUp() {
        projectDir.deleteRecursively()
    }

    @Test
    fun `a passing run is skipped until what the task reads changes`() {
        assertEquals(TaskOutcome.SUCCESS, render())
        assertEquals(TaskOutcome.SKIPPED, render())
        assertEquals(TaskOutcome.SKIPPED, render())

        // Through the task that produces its input, which the token task has to run after.
        projectDir.resolve("raw.txt").writeText("two\n")
        assertEquals(TaskOutcome.SUCCESS, render())
        assertEquals("two", projectDir.resolve("build/rendered.txt").readText())
        assertEquals(TaskOutcome.SKIPPED, render())
    }

    @Test
    fun `a change that leaves the task's own input as it was doesn't run it`() {
        assertEquals(TaskOutcome.SUCCESS, render())

        projectDir.resolve("raw.txt").writeText("one\n\n")
        assertEquals(TaskOutcome.SKIPPED, render())
    }

    @Test
    fun `a change to a file that configures the task runs it`() {
        assertEquals(TaskOutcome.SUCCESS, render())

        projectDir.resolve("threshold.txt").writeText("2\n")
        assertEquals(TaskOutcome.SUCCESS, render())
        assertEquals(TaskOutcome.SKIPPED, render())
    }

    @Test
    fun `a failed run is not recorded`() {
        assertEquals(TaskOutcome.SUCCESS, render())

        projectDir.resolve("raw.txt").writeText("broken\n")
        assertEquals(TaskOutcome.FAILED, runner().buildAndFail().task(":render")?.outcome)
        assertEquals(TaskOutcome.FAILED, runner().buildAndFail().task(":render")?.outcome)

        // Back to the text it last passed with: that pass was against another token, so it runs.
        projectDir.resolve("raw.txt").writeText("one\n")
        assertEquals(TaskOutcome.SUCCESS, render())
    }

    @Test
    fun `the rerun property and a clean both run it`() {
        assertEquals(TaskOutcome.SUCCESS, render())

        assertEquals(TaskOutcome.SUCCESS, render("-Prender.rerun"))
        assertEquals(TaskOutcome.SKIPPED, render("-Prender.rerun=false"))

        runner("clean").build()
        assertEquals(TaskOutcome.SUCCESS, render())
    }

    private fun render(vararg arguments: String): TaskOutcome? = runner("render", *arguments).build().task(":render")?.outcome

    private fun runner(vararg arguments: String = arrayOf("render")): GradleRunner =
        GradleRunner.create().withProjectDir(projectDir).withPluginClasspath().withArguments(*arguments, "--configuration-cache")
}
