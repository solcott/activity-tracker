import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

/**
 * A check with nothing to produce: [verify] throws when it fails, and passing writes [marker], so Gradle has an output to call the task up
 * to date by. A subclass declares its inputs, and `@CacheableTask`, which Gradle doesn't inherit.
 */
abstract class MarkerCheck : DefaultTask() {
    @get:OutputFile abstract val marker: RegularFileProperty

    @TaskAction
    fun run() {
        verify()
        marker.get().asFile.writeText("ok\n")
    }

    protected abstract fun verify()
}
