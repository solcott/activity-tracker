import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * The iOS-only modules (`:iosShell`, `:iosExport`): Kotlin Multiplatform with only the iOS targets (device and Apple-silicon simulator),
 * the quality checks, and the toolchain and compiler arguments every other KMP module gets from [KmpLibraryConventionPlugin]. No Android,
 * JVM or web target, no source-set groups and no test libraries: these modules hold Swift's entry points and its export, which only Xcode
 * builds.
 */
class KmpIosConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            pluginManager.apply("activitytracker.quality")
            extensions.configure<KotlinMultiplatformExtension> {
                amazonJdkToolchain(this@with)
                iosArm64()
                iosSimulatorArm64()
                compilerOptions { freeCompilerArgs.addAll(KMP_COMPILER_ARGS) }
            }
        }
}
