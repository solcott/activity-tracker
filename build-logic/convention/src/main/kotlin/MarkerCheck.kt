import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.language.base.plugins.LifecycleBasePlugin

/**
 * A check with nothing to produce: [verify] throws when it fails, and passing writes [marker], so Gradle has an output to call the task up
 * to date by. A subclass declares its inputs, and `@CacheableTask`, which Gradle doesn't inherit. It is in the `verification` group, and
 * [marker] is a file named for the task unless its registration says otherwise.
 */
abstract class MarkerCheck : DefaultTask() {
    @get:OutputFile abstract val marker: RegularFileProperty

    init {
        group = LifecycleBasePlugin.VERIFICATION_GROUP
        marker.convention(project.layout.buildDirectory.file("markerChecks/$name.txt"))
    }

    @TaskAction
    fun run() {
        verify()
        marker.get().asFile.writeText("ok\n")
    }

    protected abstract fun verify()
}
