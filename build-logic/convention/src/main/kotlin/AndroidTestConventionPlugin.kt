import com.android.build.api.dsl.TestExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * An Android test module (`com.android.test`), which instruments another module's APK from its own: SDK levels, the Amazon JDK toolchain
 * and JVM 17 bytecode as [AndroidApplicationConventionPlugin] sets them, and the quality checks. `:baselineprofile` applies it.
 */
class AndroidTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.test")
            pluginManager.apply("activitytracker.quality")

            extensions.configure<TestExtension> {
                compileSdk { fromCatalog(this@with) }
                defaultConfig {
                    minSdk = libs.version("android-minSdk").toInt()
                    targetSdk = libs.version("android-targetSdk").toInt()
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }
                compileOptions { androidBytecodeLevel() }
            }
            configureAndroidKotlin()
        }
    }
}
