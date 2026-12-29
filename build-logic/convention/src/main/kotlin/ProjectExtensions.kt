import com.android.build.api.dsl.CompileOptions
import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JvmVendorSpec
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension

internal const val OPT_IN_EXPERIMENTAL_TIME = "-opt-in=kotlin.time.ExperimentalTime"

/** The bytecode level Android code (and so anything Android loads) is compiled to. The JVM target runs on the toolchain JDK instead. */
internal const val ANDROID_BYTECODE_LEVEL = 17

/** kotlin-test and coroutines-test in [configuration]: every module's tests get both (`commonTest` in KMP modules). */
internal fun Project.addTestLibraries(configuration: String) {
    dependencies.add(configuration, "org.jetbrains.kotlin:kotlin-test")
    dependencies.add(configuration, libs.library("kotlinx-coroutines-test"))
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** The library [alias] names, as a provider to add as a dependency. */
internal fun VersionCatalog.library(alias: String): Provider<MinimalExternalModuleDependency> = findLibrary(alias).get()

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

/** Java sources compile to [ANDROID_BYTECODE_LEVEL], as Kotlin does ([configureAndroidKotlin]). */
internal fun CompileOptions.androidBytecodeLevel() {
    sourceCompatibility = JavaVersion.toVersion(ANDROID_BYTECODE_LEVEL)
    targetCompatibility = JavaVersion.toVersion(ANDROID_BYTECODE_LEVEL)
}

/** The `kotlin` extension AGP 9's built-in Kotlin registers in an Android application or test module: the toolchain and bytecode level. */
internal fun Project.configureAndroidKotlin() {
    extensions.configure<KotlinAndroidProjectExtension> {
        amazonJdkToolchain(this@configureAndroidKotlin)
        compilerOptions { jvmTarget.set(JvmTarget.fromTarget("$ANDROID_BYTECODE_LEVEL")) }
    }
}
