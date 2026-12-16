import com.ncorti.ktfmt.gradle.KtfmtExtension
import com.ncorti.ktfmt.gradle.tasks.KtfmtFormatTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType

/** Lifecycle task that runs every formatter applied to a project; `./gradlew format` formats the whole repo. */
const val FORMAT_TASK_NAME = "format"

/**
 * ktfmt in the repo's style, plus the [FORMAT_TASK_NAME] and [FAST_CHECK_TASK_NAME] lifecycle tasks. build-logic's own build script repeats
 * the style, since it can't apply its own plugin.
 */
class KtfmtConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.ncorti.ktfmt.gradle")
            extensions.configure<KtfmtExtension> {
                kotlinLangStyle()
                maxWidth.set(140)
            }
            // The plugin wires each source set's check into `check` as it meets the source set, which misses one a test suite adds
            // (the Android app's screenshotTest). The task over all of them is in both checks instead. Every project applies this
            // plugin, so this is also what gives every project a fastCheck.
            addToCheck("ktfmtCheck")
            tasks.register(FORMAT_TASK_NAME) {
                group = "formatting"
                description = "Formats this project's sources and build scripts."
                dependsOn(tasks.withType<KtfmtFormatTask>())
            }
        }
    }
}
