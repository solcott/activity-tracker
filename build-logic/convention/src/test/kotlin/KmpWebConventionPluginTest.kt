import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import org.gradle.testkit.runner.GradleRunner

/** The web convention's compiler setup, and what [registerLexiconModels] gives a module's `jvmTest`, on the lightest KMP fixture. */
class KmpWebConventionPluginTest {
    private val projectDir: File =
        createTempDirectory("kmp-web").toFile().apply {
            resolve("settings.gradle.kts")
                .writeText(
                    """
                    rootProject.name = "kmp-web-test"
                    dependencyResolutionManagement { repositories { google(); mavenCentral() } }
                    include(":lib", ":tools-lexicon")
                    """
                        .trimIndent(),
                )
            resolve("gradle").mkdirs()
            File(System.getProperty("activitytracker.versionCatalog")).copyTo(resolve("gradle/libs.versions.toml"))
            addDetektConfig()
            addDetektRulesStub()
            resolve("tools-lexicon").mkdirs()
            resolve("tools-lexicon/build.gradle.kts").writeText("plugins { java }\n")
            listOf("lexicons/record.json", "upstream-overrides.json", "lib/lexicon-overrides.json").forEach {
                resolve(it).apply { parentFile.mkdirs() }.writeText("{}")
            }
            resolve("lib/build.gradle.kts")
                .writeText(
                    """
                    plugins { id("activitytracker.kmp.web") }

                    kotlin { jvm() }

                    registerLexiconModels(listOf(isolated.rootProject.projectDirectory.file("upstream-overrides.json")))

                    // Only the declared inputs matter here, and resolving the classpath needs a JDK toolchain TestKit can't provision.
                    tasks.named<Test>("jvmTest") {
                        classpath = files()
                        testClassesDirs = files()
                    }

                    tasks.register("printCompilerArgs") {
                        val args = kotlin.compilerOptions.freeCompilerArgs
                        doLast { println("args=${'$'}{args.get()}") }
                    }

                    tasks.register("printJvmTestInputs") {
                        val inputs = tasks.named("jvmTest").map { t -> t.inputs.files.filter { it.extension == "json" } }
                        doLast { println("inputs=${'$'}{inputs.get().map { it.name }.sorted()}") }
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
    fun `a web module compiles with every KMP module's arguments`() {
        val output = runner(":lib:printCompilerArgs").build().output

        KMP_COMPILER_ARGS.forEach { assertContains(output, it) }
    }

    @Test
    fun `the lexicons and every overrides file are inputs of jvmTest`() {
        val output = runner(":lib:printJvmTestInputs").build().output

        assertContains(output, "inputs=[lexicon-overrides.json, record.json, upstream-overrides.json]")
    }

    private fun runner(vararg tasks: String): GradleRunner =
        GradleRunner.create().withProjectDir(projectDir).withPluginClasspath().withArguments(*tasks)
}
