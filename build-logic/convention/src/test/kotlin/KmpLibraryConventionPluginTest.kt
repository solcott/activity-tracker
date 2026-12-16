import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.gradle.testkit.runner.GradleRunner

class KmpLibraryConventionPluginTest {
    private val projectDir: File =
        createTempDirectory("kmp-library").toFile().apply {
            resolve("settings.gradle.kts")
                .writeText(
                    """
                    rootProject.name = "kmp-library-test"
                    dependencyResolutionManagement { repositories { google(); mavenCentral() } }
                    include(":lib")
                    """
                        .trimIndent(),
                )
            resolve("gradle").mkdirs()
            File(System.getProperty("activitytracker.versionCatalog")).copyTo(resolve("gradle/libs.versions.toml"))
            addDetektConfig()
            addDetektRulesStub()
            resolve("local.properties").writeText("sdk.dir=${androidSdk()}")
            resolve("lib").mkdirs()
            resolve("lib/build.gradle.kts")
                .writeText(
                    """
                    plugins {
                        id("activitytracker.kmp.library")
                        id("com.google.devtools.ksp")
                    }

                    // Stands in for AGP's lint tasks, which can't be realized here: their JDK toolchain is provisioned
                    // by the real build's foojay resolver, and TestKit has its own Gradle home.
                    val lintProbe = tasks.register("lintProbe")
                    tasks.register("printLintOrder") {
                        val after = provider { lintProbe.get().let { t -> t.mustRunAfter.getDependencies(t).map { it.name }.sorted() } }
                        doLast { println("lintRunsAfter=${'$'}{after.get()}") }
                    }

                    // What fastCheck depends on directly. A dry run would go on to the compilations, whose JDK toolchain
                    // can't be provisioned here either.
                    tasks.register("printFastCheck") {
                        val checks = provider { tasks.getByName("fastCheck").let { t -> t.taskDependencies.getDependencies(t).map { it.name }.sorted() } }
                        doLast { println("fastCheck=${'$'}{checks.get()}") }
                    }

                    // Each source set with the ones it depends on directly: "iosMain<-nonWebMain".
                    tasks.register("printDependsOn") {
                        val edges = provider { kotlin.sourceSets.map { set -> set.name + "<-" + set.dependsOn.map { it.name }.sorted().joinToString("+") } }
                        doLast { println("dependsOn=${'$'}{edges.get().sorted()}") }
                    }

                    tasks.register("printSourceSets") {
                        val names = provider { kotlin.sourceSets.names.sorted() }
                        doLast { println("sourceSets=${'$'}{names.get()}") }
                    }

                    tasks.register("printWasmTestLink") {
                        val enabled = provider { tasks.getByName("compileTestDevelopmentExecutableKotlinWasmJs").enabled }
                        doLast { println("wasmTestLinkEnabled=${'$'}{enabled.get()}") }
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
    fun `lint tasks run after the module's KSP tasks`() {
        val result = runner(":lib:printLintOrder").build()

        val after = result.output.lineSequence().single { it.startsWith("lintRunsAfter=") }
        assertContains(after, "kspAndroidMain")
        assertContains(after, "kspKotlinJvm")
        assertContains(after, "kspKotlinWasmJs")
    }

    @Test
    fun `a module with no sources for them gets no groups and no Android host tests`() {
        val sourceSets = sourceSets()

        listOf("commonMain", "commonTest", "jvmMain", "androidMain", "wasmJsMain", "iosArm64Main", "iosSimulatorArm64Test").forEach {
            assertContains(sourceSets, it)
        }
        val groups = listOf("web", "native", "apple", "ios", "commonJvm", "nonWeb", "nonAndroid", "nonApple", "mobile", "nonMobile")
        (groups.flatMap { listOf("${it}Main", "${it}Test") } + "androidHostTest").forEach {
            assertFalse(it in sourceSets, "$it in $sourceSets")
        }
    }

    @Test
    fun `a group's source directory declares that group, Main and Test`() {
        projectDir.resolve("lib/src/nonWebMain/kotlin").mkdirs()
        projectDir.resolve("lib/src/commonJvmTest/kotlin").mkdirs()
        projectDir.resolve("lib/src/iosTest/kotlin").mkdirs()

        val sourceSets = sourceSets()

        listOf("nonWebMain", "nonWebTest", "commonJvmMain", "commonJvmTest", "iosMain", "iosTest").forEach {
            assertContains(sourceSets, it)
        }
        listOf("nonAndroidMain", "nonAppleMain", "nonMobileMain", "appleMain", "nativeMain", "webMain").forEach {
            assertFalse(it in sourceSets, "$it in $sourceSets")
        }
    }

    @Test
    fun `a native group's source set sees a custom group's, and a target's does where the module has no native group`() {
        projectDir.resolve("lib/src/nonWebMain/kotlin").mkdirs()
        assertContains(dependsOn("iosArm64Main"), "nonWebMain")

        projectDir.resolve("lib/src/iosMain/kotlin").mkdirs()
        assertEquals(listOf("nonWebMain"), dependsOn("iosMain"))
        assertEquals(listOf("iosMain"), dependsOn("iosArm64Main"))

        projectDir.resolve("lib/src/nativeMain/kotlin").mkdirs()
        assertEquals(listOf("nonWebMain"), dependsOn("nativeMain"))
        assertEquals(listOf("nativeMain"), dependsOn("iosMain"))
    }

    @Test
    fun `a web directory declares the web group over the wasm target`() {
        projectDir.resolve("lib/src/webMain/kotlin").mkdirs()

        assertEquals(listOf("webMain"), dependsOn("wasmJsMain"))
        assertEquals(listOf("commonMain"), dependsOn("webMain"))
    }

    @Test
    fun `Android-only sources turn on Android host tests`() {
        projectDir.resolve("lib/src/androidMain/kotlin").mkdirs()

        assertContains(sourceSets(), "androidHostTest")
    }

    @Test
    fun `the wasm test executable isn't linked for the disabled wasm tests`() {
        val result = runner(":lib:printWasmTestLink").build()

        assertContains(result.output, "wasmTestLinkEnabled=false")
    }

    @Test
    fun `fastCheck runs the JVM target's tests, not every target's`() {
        val result = runner(":lib:printFastCheck").build()

        val fastCheck =
            result.output.lineSequence().single { it.startsWith("fastCheck=") }.removePrefix("fastCheck=[").removeSuffix("]").split(", ")
        listOf("jvmTest", "ktfmtCheck", "detektAll", "checkSortDependencies", "checkModuleBoundaries").forEach {
            assertContains(fastCheck, it)
        }
        // check's allTests adds the iOS simulator's tests and commonTest's wasm compilation.
        val native = fastCheck.filter { task -> listOf("allTests", "Wasm", "Ios", "Native").any { it in task } }
        assertFalse(native.any(), "fastCheck runs $native")
    }

    private fun sourceSets(): List<String> =
        runner(":lib:printSourceSets")
            .build()
            .output
            .lineSequence()
            .single { it.startsWith("sourceSets=") }
            .removePrefix("sourceSets=[")
            .removeSuffix("]")
            .split(", ")

    /** The source sets [sourceSet] depends on directly. */
    private fun dependsOn(sourceSet: String): List<String> =
        runner(":lib:printDependsOn")
            .build()
            .output
            .lineSequence()
            .single { it.startsWith("dependsOn=") }
            .removePrefix("dependsOn=[")
            .removeSuffix("]")
            .split(", ")
            .single { it.startsWith("$sourceSet<-") }
            .substringAfter("<-")
            .split("+")
            .filter { it.isNotEmpty() }

    private fun runner(vararg args: String): GradleRunner =
        GradleRunner.create().withProjectDir(projectDir).withPluginClasspath().withArguments(*args, "--configuration-cache")

    private fun androidSdk(): String =
        System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT") ?: "${System.getProperty("user.home")}/Library/Android/sdk"
}
