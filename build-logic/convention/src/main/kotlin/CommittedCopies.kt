import java.io.File
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * The files of [expected] (each committed file to the text a generator writes for it) that are missing or hold other text, line endings
 * aside, so a checkout that writes CRLF passes.
 */
fun differingCopies(expected: Map<File, String>): List<File> {
    fun text(text: String) = text.replace("\r\n", "\n")
    return expected.filter { (file, generated) -> !file.isFile || text(file.readText()) != text(generated) }.keys.toList()
}

/**
 * Fails when a committed copy of a generated file ([committed], one file, which may be missing) differs from what the generator now writes
 * ([generated]), naming the command that rewrites it ([fix]). Reads text only, so it is part of `check` on every machine.
 */
abstract class CheckCommittedCopy : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val generated: RegularFileProperty

    /** The committed copy, as a collection so the check runs, and fails, while it is missing. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE) abstract val committed: ConfigurableFileCollection

    /** The command that rewrites the committed copy. */
    @get:Input abstract val fix: Property<String>

    @get:OutputFile abstract val marker: RegularFileProperty

    @TaskAction
    fun check() {
        val copy = committed.singleFile
        if (differingCopies(mapOf(copy to generated.get().asFile.readText())).isNotEmpty()) {
            throw GradleException("${copy.name} differs from what its generator now writes. Run ${fix.get()} and commit the result.")
        }
        marker.get().asFile.writeText("ok\n")
    }
}
