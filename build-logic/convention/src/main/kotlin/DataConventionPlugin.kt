import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * The data layer's modules (`:core-data` and `:core-data-*`, dev/module-boundaries): a KMP library with serialization and Metro, on the
 * shared plumbing (`:core-data-base`, which every other one builds on) and kotlinx-datetime. Only a module of [DATA_MODULE_LAYERS] may
 * apply it, so a new data module is given its layer, which `checkModuleBoundaries` then holds it to.
 */
class DataConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            require(path in DATA_MODULE_LAYERS) {
                "$path applies activitytracker.data but has no layer: add it to DATA_MODULE_LAYERS (ModuleBoundaries.kt)"
            }
            pluginManager.apply("activitytracker.kmp.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            pluginManager.apply("dev.zacsweers.metro")
            extensions.configure<KotlinMultiplatformExtension> {
                sourceSets.getByName("commonMain").dependencies {
                    if (path != CORE_DATA_BASE) api(project(CORE_DATA_BASE))
                    implementation(libs.findLibrary("kotlinx-datetime").get())
                }
            }
        }
}
