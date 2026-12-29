import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/** What [registerLexiconModels] gives a module: the generator task and the detekt config of the types it generates. */
class LexiconModels(val task: TaskProvider<JavaExec>, val detektTypes: Provider<RegularFile>)

/**
 * Registers `generateLexiconModels` (dev/lexicon-mirror), which writes the Kotlin mirror of the generated namespaces this module's
 * `lexicon-overrides.json` owns from `lexicons/` with `:tools-lexicon`, and adds its output to `commonMain`. [dependencyOverrides] are the
 * overrides files of the lexicon modules this one depends on: the generator knows their namespaces, which ours refer to, but writes only
 * ours. The detekt config it writes names every generated type, the dependencies' too.
 *
 * It also makes `lexicons/` and those overrides files inputs of `jvmTest`, whose drift check (`LexiconMirrorTest`) reads them.
 */
fun Project.registerLexiconModels(dependencyOverrides: List<RegularFile> = emptyList()): LexiconModels {
    // The generator, run from :tools-lexicon's runtime classpath.
    val generator = configurations.create("lexiconGenerator") { isCanBeConsumed = false }
    dependencies.add(generator.name, dependencies.project(mapOf("path" to ":tools-lexicon")))
    val sources = layout.buildDirectory.dir("generated/lexicon/commonMain/kotlin")
    val detektTypes = layout.buildDirectory.file("generated/lexicon/detekt/generated-lexicon.yml")
    val lexicons = isolated.rootProject.projectDirectory.dir("lexicons")
    val overrides = layout.projectDirectory.file("lexicon-overrides.json")
    val task =
        tasks.register("generateLexiconModels", JavaExec::class.java) {
            group = "build"
            description = "Generates the Kotlin mirror of this module's generated lexicon namespaces from lexicons/ and its overrides."
            classpath = generator
            mainClass.set("io.github.solcott.activitytracker.tools.lexicon.GeneratorMainKt")
            inputs.dir(lexicons).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
            inputs.file(overrides).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("overrides")
            inputs.files(dependencyOverrides).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("dependencyOverrides")
            outputs.dir(sources).withPropertyName("output")
            outputs.file(detektTypes).withPropertyName("detektTypes")
            outputs.cacheIf { true }
            argumentProviders.add(
                CommandLineArgumentProvider {
                    listOf(lexicons, overrides).map { it.asFile.absolutePath } +
                        listOf(sources.get(), detektTypes.get()).map { it.asFile.absolutePath } +
                        dependencyOverrides.map { it.asFile.absolutePath }
                },
            )
        }
    extensions.getByType<KotlinMultiplatformExtension>().sourceSets.named("commonMain") {
        kotlin.srcDir(files(sources).builtBy(task))
    }
    tasks.named<Test>("jvmTest") {
        inputs.dir(lexicons).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
        inputs.file(overrides).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("overrides")
        inputs.files(dependencyOverrides).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("dependencyOverrides")
    }
    return LexiconModels(task, detektTypes)
}
