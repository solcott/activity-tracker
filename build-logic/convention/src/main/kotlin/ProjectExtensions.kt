import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JvmVendorSpec
import org.gradle.kotlin.dsl.getByType
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension

internal const val OPT_IN_EXPERIMENTAL_TIME = "-opt-in=kotlin.time.ExperimentalTime"

/** The bytecode level Android code (and so anything Android loads) is compiled to. The JVM target runs on the toolchain JDK instead. */
internal const val ANDROID_BYTECODE_LEVEL = 17

/** kotlin-test and coroutines-test in [configuration]: every module's tests get both (`commonTest` in KMP modules). */
internal fun Project.addTestLibraries(configuration: String) {
    dependencies.add(configuration, "org.jetbrains.kotlin:kotlin-test")
    dependencies.add(configuration, libs.findLibrary("kotlinx-coroutines-test").get())
}

/**
 * Makes `check` run [tasks] (task names, providers or tasks), once a plugin that has `check` (`base`, through any language plugin) is
 * applied. The one way a plugin or a module script adds a verification task to `check`.
 */
fun Project.addToCheck(vararg tasks: Any) {
    plugins.withType(LifecycleBasePlugin::class.java) {
        this@addToCheck.tasks.named(LifecycleBasePlugin.CHECK_TASK_NAME) { dependsOn(*tasks) }
    }
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.version(alias: String): String = findVersion(alias).get().requiredVersion

/**
 * Sets the catalog's `android-compileSdk`, which may name a minor release (`37.2`: MapLibre Compose 0.21 needs it), so it can't be read as
 * a whole number.
 */
internal fun CompileSdkSpec.fromCatalog(project: Project) {
    val (major, minor) = project.libs.version("android-compileSdk").split('.').map(String::toInt).let { it[0] to it.getOrNull(1) }
    version = release(major) { minorApiLevel = minor }
}

/** `:core-atproto` -> `io.github.solcott.activitytracker.core.atproto` */
internal val Project.derivedNamespace: String
    get() = "io.github.solcott.activitytracker" + path.replace(':', '.').replace('-', '.')

/** Whether the module has a `src/<sourceSet>` directory. A configuration input, so adding the directory reconfigures the build. */
internal fun Project.hasSourceSetDir(sourceSet: String): Boolean = layout.projectDirectory.dir("src/$sourceSet").asFile.isDirectory

/**
 * Compiles with the catalog's `jdk` version from Amazon (Corretto); foojay provisions it if missing. Bytecode targets are set separately.
 */
internal fun KotlinBaseExtension.amazonJdkToolchain(project: Project) = jvmToolchain {
    languageVersion.set(JavaLanguageVersion.of(project.libs.version("jdk").toInt()))
    vendor.set(JvmVendorSpec.AMAZON)
}
