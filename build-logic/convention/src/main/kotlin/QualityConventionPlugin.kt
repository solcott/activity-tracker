import com.squareup.sort.SortDependenciesTask
import dev.detekt.gradle.Detekt
import dev.detekt.gradle.DetektCreateBaselineTask
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.FileTreeElement
import org.gradle.api.specs.Spec
import org.gradle.api.tasks.testing.AbstractTestTask
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/**
 * Formatting and static analysis for every module: ktfmt, sort-dependencies, detekt with the Compose rules, the module-boundaries check,
 * (in modules that apply the Compose compiler) the Compose stability check, Kotlin's strict equality check, every test failure's full
 * message in the console, and headless test JVMs.
 */
class QualityConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("activitytracker.ktfmt")
            pluginManager.apply("com.squareup.sort-dependencies")
            tasks.named(FORMAT_TASK_NAME) { dependsOn(tasks.withType<SortDependenciesTask>()) }

            pluginManager.apply("dev.detekt")
            extensions.configure<DetektExtension> {
                // Plain (no type resolution) analysis of every source set; the default only covers
                // src/main and src/test, which KMP modules don't have.
                source.setFrom(fileTree("src") { include("**/*.kt") })
                buildUponDefaultConfig.set(true)
                // `isolated` is incubating (Isolated Projects); re-check on Gradle upgrades.
                // detekt.yml, then the generated types NameGeneratedLexiconArguments checks (:core-lexicon's generateLexiconDetektTypes).
                @Suppress("UnstableApiUsage") val configDir = isolated.rootProject.projectDirectory.dir("config/detekt")
                config.setFrom(configDir.file("detekt.yml"), configDir.file("generated-lexicon.yml"))
                baseline.set(layout.projectDirectory.file("detekt-baseline.xml"))
                parallel.set(true)
            }
            dependencies.add("detektPlugins", libs.findLibrary("compose-rules-detekt").get())
            // The repo's own rules (UseTextFieldState). Not in that module itself, which detekt then analyzes with only the stock rules.
            if (path != DETEKT_RULES_PATH) dependencies.add("detektPlugins", project(DETEKT_RULES_PATH))

            // The per-source-set and type-resolution tasks analyze every Kotlin source dir, which
            // includes generated ones (KSP output). A pattern can't match those: each generated dir is
            // itself a source root, so excluded paths are matched on the absolute file instead.
            val buildDir = layout.buildDirectory
            val generated = Spec<FileTreeElement> { it.file.startsWith(buildDir.get().asFile) }
            // Detekt analyzes with its own Kotlin compiler (2.4), older than the build's (2.5), where unnamed local variables
            // (`val _ = …`) are still experimental: without the flag each one is a compiler error in the type-resolution tasks.
            // Drop it once detekt's compiler is 2.5. The remaining "compiler errors found during analysis" are detekt's own
            // gaps: no compiler plugins (kotlinx-serialization's `serializer()`, detekt#7531) and expect/actual across KMP
            // source sets read as one fragment (detekt#9602).
            tasks.withType<Detekt>().configureEach {
                exclude(generated)
                freeCompilerArgs.add(UNNAMED_LOCAL_VARIABLES)
            }
            tasks.withType<DetektCreateBaselineTask>().configureEach {
                exclude(generated)
                freeCompilerArgs.add(UNNAMED_LOCAL_VARIABLES)
            }

            // Left out, because each would only repeat another task's analysis: the per-source-set tasks (the plain task covers
            // the same files with the same rules and baseline), and the Android compilation's in a module with no Android-only
            // sources (its files are a subset of detektMainJvm's). The hot-reload dev compilation has no sources of its own.
            val hasAndroidSources = hasSourceSetDir("androidMain")
            val detektAll =
                tasks.register("detektAll") {
                    group = "verification"
                    description = "Runs the plain detekt task and the type-resolution ones, each file once per kind of analysis."
                    dependsOn(
                        tasks.withType<Detekt>().named { name ->
                            !name.endsWith("SourceSet") && name != "detektDevJvm" && (hasAndroidSources || name != "detektMainAndroid")
                        },
                    )
                }
            // Detekt only wires the plain task into check; the type-resolution ones find what it can't (`!!`, unused properties).
            plugins.withType<LifecycleBasePlugin> { tasks.named(LifecycleBasePlugin.CHECK_TASK_NAME) { dependsOn(detektAll) } }

            // CI keeps only the console: without the message, a Turbine timeout and a wrong value both read "AssertionError at Test.kt:N".
            tasks.withType<AbstractTestTask>().configureEach { testLogging.exceptionFormat = TestExceptionFormat.FULL }
            // On macOS a test JVM that loads AWT (Skiko, layoutlib) takes a Dock icon and the keyboard focus; headless, it never shows.
            tasks.withType<Test>().configureEach { systemProperty("java.awt.headless", "true") }

            // Kotlin 2.5's check for `==` and `!=` between structural classes (data classes, data objects, final value classes, enums) that
            // can never hold, such as a `Did` against a `Handle`. A diagnostic only: it changes no generated code, so every compilation
            // gets it.
            tasks.withType<KotlinCompilationTask<*>>().configureEach { compilerOptions.freeCompilerArgs.add(STRICT_EQUALITY) }

            pluginManager.withPlugin("org.jetbrains.kotlin.plugin.compose") { configureComposeStability() }
            configureModuleBoundaries()
        }
    }
}

private const val DETEKT_RULES_PATH = ":detekt-rules"
private const val UNNAMED_LOCAL_VARIABLES = "-XXLanguage:+UnnamedLocalVariables"
private const val STRICT_EQUALITY = "-Xstrict-equality-for-structural-classes"
