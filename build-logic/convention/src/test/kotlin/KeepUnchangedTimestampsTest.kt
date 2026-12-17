import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome

private const val LONG_AGO = 1_000_000_000_000L

class KeepUnchangedTimestampsTest {
    private val projectDir: File by lazy {
        createTempDirectory("keep-unchanged-timestamps").toFile().apply {
            resolve("settings.gradle.kts").writeText("rootProject.name = \"keep-unchanged-timestamps-test\"\n")
            // Stands in for the Kotlin plugin's copy into Xcode's products directory, which exists only in Xcode's build phase: like it,
            // a task named copy…SPMIntermediates that writes every file again whenever one of them changed.
            resolve("build.gradle.kts")
                .writeText(
                    """
                    plugins {
                        base
                        id("activitytracker.swift.export")
                    }

                    tasks.register<Copy>("copyDebugSPMIntermediates") {
                        from("exported")
                        into(layout.buildDirectory.dir("products"))
                    }

                    // The real copy knows its outputs only from a list the export step before it writes, read each time they are asked
                    // for: a getter, which the configuration cache doesn't store.
                    abstract class CopyListed : DefaultTask() {
                        @get:InputFile abstract val list: RegularFileProperty
                        @get:Internal abstract val into: DirectoryProperty
                        @get:OutputFiles val copies: List<File> get() = list.get().asFile.readLines().map { into.get().file(it).asFile }
                        @TaskAction fun copy() = copies.forEach { it.parentFile.mkdirs(); it.writeText(it.name) }
                    }
                    val listModules = tasks.register("listModules") {
                        val list = layout.buildDirectory.file("modules.txt")
                        outputs.file(list)
                        doLast { list.get().asFile.writeText("Contract.swiftmodule\nShell.swiftmodule") }
                    }
                    tasks.register<CopyListed>("copyListedSPMIntermediates") {
                        list.fileProvider(listModules.map { it.outputs.files.singleFile })
                        into.set(layout.buildDirectory.dir("listed"))
                    }
                    """
                        .trimIndent(),
                )
            exported("Contract.swiftmodule/arm64.swiftmodule", root = this).writeText("contract 1")
            exported("Shell.swiftmodule/arm64.swiftmodule", root = this).writeText("shell 1")
            exported("libKotlin.a", root = this).writeText("library 1")
        }
    }

    private fun exported(path: String, root: File = projectDir): File = root.resolve("exported/$path").apply { parentFile.mkdirs() }

    private fun product(path: String): File = projectDir.resolve("build/products/$path")

    @AfterTest
    fun cleanUp() {
        projectDir.deleteRecursively()
    }

    private fun copy(task: String = "copyDebugSPMIntermediates") {
        val result =
            GradleRunner.create().withProjectDir(projectDir).withPluginClasspath().withArguments(task, "--configuration-cache").build()
        assertEquals(TaskOutcome.SUCCESS, result.task(":$task")?.outcome)
    }

    @Test
    fun `a file whose content is what it was keeps its time, and the other files are restamped`() {
        val files = listOf(File(projectDir, "same").apply { writeText("a") }, File(projectDir, "changed").apply { writeText("b") })
        files.forEach { it.setLastModified(LONG_AGO) }
        val before = fileStamps(files + File(projectDir, "missing"))

        files.forEach { it.writeText(if (it.name == "same") "a" else "c") }

        assertEquals(1, restoreUnchangedTimestamps(before))
        assertEquals(LONG_AGO, files[0].lastModified())
        assertNotEquals(LONG_AGO, files[1].lastModified())
    }

    @Test
    fun `the export's copy keeps the time of a module file it rewrites unchanged, across configuration cache runs`() {
        copy()
        val contract = product("Contract.swiftmodule/arm64.swiftmodule")
        val shell = product("Shell.swiftmodule/arm64.swiftmodule")
        val library = product("libKotlin.a")
        listOf(contract, shell, library).forEach { it.setLastModified(LONG_AGO) }

        // What a Kotlin edit inside a function does: the library changes and no module file does. Then one that changes a contract.
        exported("libKotlin.a").writeText("library 2")
        copy()
        assertEquals(LONG_AGO, contract.lastModified())
        assertEquals(LONG_AGO, shell.lastModified())
        assertNotEquals(LONG_AGO, library.lastModified())

        exported("Contract.swiftmodule/arm64.swiftmodule").writeText("contract 2")
        copy()
        assertEquals("contract 2", contract.readText())
        assertNotEquals(LONG_AGO, contract.lastModified())
        assertEquals(LONG_AGO, shell.lastModified())
    }

    @Test
    fun `a first build stores the configuration cache when the copy knows its outputs only once the task before it has run`() {
        copy("copyListedSPMIntermediates")

        assertEquals("Shell.swiftmodule", projectDir.resolve("build/listed/Shell.swiftmodule").readText())
    }
}
