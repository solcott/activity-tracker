import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.TaskProvider
import org.gradle.language.base.plugins.LifecycleBasePlugin

/**
 * `check` without what takes a wasm or Kotlin/Native compilation or the screenshot suite: `./gradlew fastCheck` is the check to run while
 * working, and `check` the one to run before a merge. After a Kotlin change those three are most of `check`'s time, and they find what the
 * JVM and Android checks can't (a missing `actual`, a declaration that doesn't link, a changed screen), which is rarely what the change in
 * hand broke.
 *
 * It runs every task [addToCheck] is given, and the ones in [PLUGIN_CHECKS] that a module has. A task that needs one of the three joins
 * `check` through [addToFullCheck] instead.
 */
const val FAST_CHECK_TASK_NAME = "fastCheck"

/**
 * The tasks their own plugins wire into `check` that [FAST_CHECK_TASK_NAME] runs too, in a module that has them: sorted dependencies, the
 * JVM target's tests in a KMP module (`check` runs `allTests`, which adds the iOS simulator's), a JVM or Android module's `test`, the
 * Android host tests and the Android app's lint.
 */
private val PLUGIN_CHECKS = setOf("checkSortDependencies", "jvmTest", "test", "testAndroidHostTest", "lint")

/** This project's [FAST_CHECK_TASK_NAME], registered on first use. */
internal val Project.fastCheck: TaskProvider<Task>
    get() {
        if (FAST_CHECK_TASK_NAME in tasks.names) return tasks.named(FAST_CHECK_TASK_NAME)
        // By name, so a task a plugin registers later still joins and none is realized to find out.
        val pluginChecks = tasks.named { it in PLUGIN_CHECKS }
        return tasks.register(FAST_CHECK_TASK_NAME) {
            group = LifecycleBasePlugin.VERIFICATION_GROUP
            description = "Runs the checks that need no wasm or Kotlin/Native compilation and no screenshot run; check runs them all."
            dependsOn(pluginChecks)
        }
    }

/**
 * Makes `check` run [tasks] (task names, providers or tasks), once a plugin that has `check` (`base`, through any language plugin) is
 * applied, and [FAST_CHECK_TASK_NAME] with it. The one way a plugin or a module script adds a verification task to `check`, unless the task
 * needs a wasm or Kotlin/Native compilation or takes minutes: that one goes to [addToFullCheck].
 */
fun Project.addToCheck(vararg tasks: Any) {
    addToFullCheck(*tasks)
    fastCheck.configure { dependsOn(*tasks) }
}

/**
 * Makes `check` run [tasks] and leaves them out of [FAST_CHECK_TASK_NAME]: for a task that compiles or links wasm or Kotlin/Native code, or
 * runs for minutes whenever a module changes (the web app's link, the screenshot suite).
 */
fun Project.addToFullCheck(vararg tasks: Any) {
    plugins.withType(LifecycleBasePlugin::class.java) {
        this@addToFullCheck.tasks.named(LifecycleBasePlugin.CHECK_TASK_NAME) { dependsOn(*tasks) }
    }
}
