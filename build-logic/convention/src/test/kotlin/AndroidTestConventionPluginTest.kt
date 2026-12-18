import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import org.gradle.testkit.runner.GradleRunner

class AndroidTestConventionPluginTest {
    private val projectDir: File =
        createTempDirectory("android-test").toFile().apply {
            resolve("settings.gradle.kts")
                .writeText(
                    """
                    rootProject.name = "android-test-test"
                    dependencyResolutionManagement { repositories { google(); mavenCentral() } }
                    include(":app", ":benchmark")
                    """
                        .trimIndent(),
                )
            resolve("gradle").mkdirs()
            File(System.getProperty("activitytracker.versionCatalog")).copyTo(resolve("gradle/libs.versions.toml"))
            addDetektConfig()
            addDetektRulesStub()
            resolve("local.properties").writeText("sdk.dir=${androidSdk()}")
            resolve("app").mkdirs()
            resolve("app/build.gradle.kts")
                .writeText(
                    """
                    plugins { id("activitytracker.android.application") }

                    android { namespace = "com.example.app" }
                    """
                        .trimIndent(),
                )
            resolve("benchmark").mkdirs()
            resolve("benchmark/build.gradle.kts")
                .writeText(
                    """
                    plugins { id("activitytracker.android.test") }

                    android {
                        namespace = "com.example.benchmark"
                        targetProjectPath = ":app"
                        println("compileSdk=${'$'}{listOfNotNull(compileSdk, compileSdkMinor).joinToString(".")}")
                        println("minSdk=${'$'}{defaultConfig.minSdk}")
                        println("runner=${'$'}{defaultConfig.testInstrumentationRunner}")
                    }

                    afterEvaluate { println("detektAll=${'$'}{tasks.names.contains("detektAll")}") }
                    """
                        .trimIndent(),
                )
        }

    @AfterTest
    fun cleanUp() {
        projectDir.deleteRecursively()
    }

    @Test
    fun `a test module takes the app's SDK levels, the test runner and the quality checks`() {
        val catalog = File(System.getProperty("activitytracker.versionCatalog")).readText()
        fun catalogVersion(name: String) = Regex("""$name = "([^"]+)"""").find(catalog)!!.groupValues[1]

        val result = GradleRunner.create().withProjectDir(projectDir).withPluginClasspath().withArguments(":benchmark:help").build()

        assertContains(result.output, "compileSdk=${catalogVersion("android-compileSdk")}\n")
        assertContains(result.output, "minSdk=${catalogVersion("android-minSdk")}\n")
        assertContains(result.output, "runner=androidx.test.runner.AndroidJUnitRunner\n")
        assertContains(result.output, "detektAll=true\n")
    }

    private fun androidSdk(): String =
        System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT") ?: "${System.getProperty("user.home")}/Library/Android/sdk"
}
