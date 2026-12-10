import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A contract module (`activitytracker.module.api`): Screens, States and Events that presenters and UIs both depend on. States are what UIs
 * take as params, so every class must be statically stable. The iOS app exports them to Swift, so they hold nothing Swift export rejects
 * (`checkSwiftExportSources`). Applied by [FeatureApiConventionPlugin] and by `:app-common-api`, the contracts several features share.
 */
class ContractModuleConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("activitytracker.kmp.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            // Every contract module is exported to Swift whole (dev/ios-swift-interop).
            pluginManager.apply("activitytracker.swift.contract")
            extensions.configure<ComposeStabilityExtension> { strictClasses.set(true) }
            extensions.configure<KotlinMultiplatformExtension> {
                optInSubCircuit()
                sourceSets.getByName("commonMain").dependencies {
                    api(libs.findLibrary("circuit-runtime").get())
                    api(libs.findLibrary("circuitx-subcircuit").get())
                    api(libs.findLibrary("dataresult-uistate").get())
                    api(libs.findLibrary("kotlinx-collections-immutable").get())
                    implementation(libs.findLibrary("compose-runtime").get())
                }
            }
        }
}

/** A feature's contracts (`feature/<name>/api`, `:feature-<name>-api`): a [ContractModuleConventionPlugin] other features navigate to. */
class FeatureApiConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("activitytracker.module.api")
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            pluginManager.apply("dev.zacsweers.metro")
            extensions.configure<KotlinMultiplatformExtension> {
                sourceSets.getByName("commonMain").dependencies {
                    api(project(APP_COMMON_API))
                    api(libs.findLibrary("circuit-serialization").get())
                }
            }
        }
}

/**
 * A presenter module (`activitytracker.module.presenter`): Compose runtime and no UI, Circuit's presenter side, and its tests' Circuit and
 * Ktor fakes. Applied by [FeaturePresenterConventionPlugin] and by `:app-common-presenter`, the presenter helpers several features share.
 */
class PresenterModuleConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("activitytracker.kmp.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("dev.zacsweers.metro")
            extensions.configure<KotlinMultiplatformExtension> {
                optInSubCircuit()
                sourceSets.getByName("commonMain").dependencies {
                    implementation(libs.findLibrary("circuit-codegen-annotations").get())
                    implementation(libs.findLibrary("circuit-retained").get())
                    implementation(libs.findLibrary("circuit-runtime").get())
                    implementation(libs.findLibrary("circuit-runtime-presenter").get())
                    implementation(libs.findLibrary("compose-runtime").get())
                    implementation(libs.findLibrary("compose-runtime-saveable").get())
                    implementation(libs.findLibrary("dataresult-uistate-circuit").get())
                }
                sourceSets.getByName("jvmTest").dependencies {
                    implementation(libs.findLibrary("circuit-test").get())
                    implementation(libs.findLibrary("circuitx-subcircuit-test").get())
                    implementation(libs.findLibrary("ktor-client-mock").get())
                }
            }
        }
}

/**
 * A feature's presenters (`:feature-<name>-presenter`): a [PresenterModuleConventionPlugin] over its own `-api` module, the shared
 * presenter helpers and the data layer; its tests get the shared presenter test fixtures.
 */
class FeaturePresenterConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("activitytracker.module.presenter")
            extensions.configure<KotlinMultiplatformExtension> {
                sourceSets.getByName("commonMain").dependencies {
                    api(project(siblingApiPath(PRESENTER_SUFFIX)))
                    implementation(project(APP_COMMON_PRESENTER))
                    // The repositories a presenter reads and writes through; its contracts never see them (dev/module-boundaries).
                    implementation(project(CORE_DATA))
                }
                sourceSets.getByName("jvmTest").dependencies { implementation(project(APP_COMMON_PRESENTER_TESTING)) }
            }
        }
}

/**
 * A UI module (`activitytracker.module.ui`): Compose UI with Circuit's UI side, whose `jvmTest` renders UIs from `:app-fixtures`' samples.
 * Applied by [FeatureUiConventionPlugin] and by `:app-common-ui`, the widgets several features share.
 */
class UiModuleConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("activitytracker.kmp.compose")
            pluginManager.apply("dev.zacsweers.metro")
            extensions.configure<ComposeUiTestsExtension> { jvm.set(true) }
            extensions.configure<KotlinMultiplatformExtension> {
                optInSubCircuit()
                sourceSets.getByName("commonMain").dependencies {
                    implementation(libs.findLibrary("circuit-codegen-annotations").get())
                    implementation(libs.findLibrary("circuit-foundation").get())
                    implementation(libs.findLibrary("circuit-runtime").get())
                    implementation(libs.findLibrary("circuitx-subcircuit").get())
                }
                sourceSets.getByName("jvmTest").dependencies { implementation(project(APP_FIXTURES)) }
            }
        }
}

/**
 * A feature's UIs (`:feature-<name>-ui`): a [UiModuleConventionPlugin] built from the design system and the shared widgets, against its own
 * `-api` module.
 */
class FeatureUiConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("activitytracker.module.ui")
            extensions.configure<KotlinMultiplatformExtension> {
                sourceSets.getByName("commonMain").dependencies {
                    implementation(project(siblingApiPath(UI_SUFFIX)))
                    implementation(project(APP_COMMON_UI))
                    implementation(project(UI_DESIGNSYSTEM))
                    implementation(project(UI_RESOURCES))
                }
            }
        }
}

/**
 * SubCircuit is experimental. Opted in module-wide so Metro's generated sub-factories compile too. Not in every KMP library: where
 * SubCircuit isn't on the classpath the marker is unresolved, which Kotlin warns about (as `core/activityfile` notes of its wasm opt-in).
 */
fun KotlinMultiplatformExtension.optInSubCircuit() = compilerOptions { optIn.add("com.slack.circuit.subcircuit.ExperimentalSubCircuitApi") }

/** `:feature-search-presenter` -> `:feature-search-api`. */
private fun Project.siblingApiPath(suffix: String): String {
    require(path.endsWith(suffix)) { "$path applies a feature $suffix convention, so its path must end in $suffix" }
    return path.removeSuffix(suffix) + API_SUFFIX
}
