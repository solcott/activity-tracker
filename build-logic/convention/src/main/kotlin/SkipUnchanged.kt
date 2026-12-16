import java.util.UUID
import java.util.concurrent.Callable
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.internal.tasks.testing.filter.DefaultTestFilter
import org.gradle.api.tasks.testing.Test

/**
 * Lets the task named [taskName] skip while nothing it reads has changed since it last passed. For a task its plugin marks never up to date
 * (AGP's screenshot suite sets `outputs.upToDateWhen { false }`, which a build script can't take back), so `check` doesn't repeat minutes
 * of work over the same inputs.
 *
 * `<taskName>InputsToken` declares the task's own input files as its inputs, with [configuredBy]: the files that set the task's other
 * inputs (its build script, the version catalog), which no file input shows. It writes a new random token whenever Gradle finds any of them
 * changed, so what "changed" means is Gradle's own snapshot of them and nothing here hashes a file. A run that passes records the token it
 * ran against, and the task is skipped while that token is still the current one.
 *
 * A failed run records nothing, so it runs again. Neither does a `Test` run that covers only part of the task (`--tests`, an include or
 * exclude pattern) or ignores failures, and a filtered run is never skipped. `-P<rerunProperty>` runs the task whatever the tokens say. The
 * tokens are in `build/skip-unchanged/<taskName>`, outside the build cache: `clean` and a new checkout each run the task once.
 */
fun Project.skipWhenUnchanged(taskName: String, rerunProperty: String, vararg configuredBy: Any) {
    val dir = layout.buildDirectory.dir("skip-unchanged/$taskName")
    val current = dir.map { it.file("inputs.token") }
    val passed = dir.map { it.file("passed.token") }
    val rerun = providers.gradleProperty(rerunProperty).map { it != "false" }.orElse(false)
    val allTasks = tasks

    val token =
        tasks.register("${taskName}InputsToken") {
            description =
                "Writes a new token when what $taskName reads has changed: it is skipped while the token it last passed against is current."
            // The task's inputs, not the task: this runs after whatever produces them and before the task itself.
            inputs.files(Callable { allTasks.getByName(taskName).inputs.files }).withPropertyName("taskInputs")
            inputs.files(*configuredBy).withPropertyName("configuredBy")
            outputs.file(current)
            doLast { current.get().asFile.writeText(UUID.randomUUID().toString()) }
        }

    tasks
        .named { it == taskName }
        .configureEach {
            dependsOn(token)
            onlyIf("what it reads has changed since it last passed (-P$rerunProperty runs it anyway)") { task ->
                val lastPassed = passed.get().asFile
                rerun.get() || task.runsInPart() || !lastPassed.isFile || lastPassed.readText() != current.get().asFile.readText()
            }
            doLast { if (!runsInPart()) passed.get().asFile.writeText(current.get().asFile.readText()) }
        }
}

/** Whether this run can't stand for the whole task: a `Test` run narrowed by a filter, or one that passes with failing tests. */
private fun Task.runsInPart(): Boolean {
    if (this !is Test) return false
    // --tests lands in commandLineIncludePatterns, which only the implementation exposes.
    val filter = filter as DefaultTestFilter
    return ignoreFailures ||
        filter.includePatterns.isNotEmpty() ||
        filter.excludePatterns.isNotEmpty() ||
        filter.commandLineIncludePatterns.isNotEmpty()
}
