import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity

/**
 * What's wrong with the pins of [image] in [files] (file name to text), one line each: every file must run it by digest, and all of them
 * the same tag and digest. Comment lines don't count.
 */
internal fun imagePinFindings(image: String, files: Map<String, String>): List<String> {
    val reference = Regex("(?<![\\w./-])" + Regex.escape(image) + "(:[\\w.-]+)?@sha256:[0-9a-f]{64}")
    val pins = files.mapValues { (_, text) ->
        text.lineSequence().filterNot { it.trimStart().startsWith("#") }.flatMap { reference.findAll(it) }.map { it.value }.toSet()
    }
    val unpinned = pins.filterValues { it.isEmpty() }.keys.map { "$it doesn't run $image by digest" }
    if (unpinned.isNotEmpty() || pins.values.flatten().toSet().size <= 1) return unpinned
    return pins.flatMap { (file, found) -> found.map { "$file runs $it" } }
}

/** Fails when [files] don't all pin [image] to one tag and digest. */
@CacheableTask
abstract class CheckSameImagePin : MarkerCheck() {
    @get:Input abstract val image: Property<String>

    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val files: ConfigurableFileCollection

    override fun verify() {
        val findings = imagePinFindings(image.get(), files.files.associate { it.name to it.readText() })
        if (findings.isNotEmpty()) {
            throw GradleException("The ${image.get()} image's pins differ; bump them together:\n" + findings.joinToString("\n") { "  $it" })
        }
    }
}
