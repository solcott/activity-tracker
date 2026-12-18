import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Android application setup matching [KmpLibraryConventionPlugin]: SDK levels from the version catalog, the Amazon JDK toolchain and JVM 17
 * bytecode, and kotlin-test with coroutines-test for the unit tests.
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("activitytracker.quality")

            extensions.configure<ApplicationExtension> {
                compileSdk { fromCatalog(this@with) }
                defaultConfig {
                    minSdk = libs.version("android-minSdk").toInt()
                    targetSdk = libs.version("android-targetSdk").toInt()
                }
                compileOptions { androidBytecodeLevel() }
                // R8 shrinks, optimizes and obfuscates release builds, with AGP's default rules plus the module's src/*/keepRules.
                buildTypes.named("release") { optimization { enable = true } }
            }

            configureAndroidKotlin()
            addTestLibraries("testImplementation")
        }
    }
}
