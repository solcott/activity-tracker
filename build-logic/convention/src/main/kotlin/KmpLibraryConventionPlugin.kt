import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import com.android.build.api.withAndroid
import dev.whyoleg.cryptography.gradle.CryptographyExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinHierarchyBuilder
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSetTree

/**
 * Shared KMP setup for every client-side module: Android, iOS (device + Apple-silicon simulator), Web (wasmJs), plus a JVM target used for
 * fast unit tests and for code shared with the AppView.
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = target.applyKmpLibrary(ios = true)
}

/**
 * The KMP setup of [KmpLibraryConventionPlugin], with iOS targets or without. The Compose UI modules ([KmpComposeConventionPlugin]) have
 * none: the iOS app draws natively and links no Compose UI (ui/ios-native-shell).
 */
internal fun Project.applyKmpLibrary(ios: Boolean) {
    pluginManager.apply("org.jetbrains.kotlin.multiplatform")
    pluginManager.apply("com.android.kotlin.multiplatform.library")
    pluginManager.apply("activitytracker.quality")

    if (ios) {
        // cryptography-kotlin's CryptoKit provider is Swift. This adds linker options for the
        // *selected* Xcode's Swift libraries so iOS test executables link; Xcode app builds
        // don't need it.
        pluginManager.apply("dev.whyoleg.cryptography")
        extensions.configure<CryptographyExtension> { configureSwiftLinkerOpts.set(true) }
        excludeComposeUiOnIos()
    }

    // Lint's Kotlin analysis, building its index, can pick up files a concurrently running KSP task of
    // this module is moving between its output and kspCaches/…/backups, and then fails with
    // FileNotFoundException. Ordering only: lint doesn't need any KSP output, so it adds no work. By name, since
    // iterating a filtered task collection would realize every task in the module.
    pluginManager.withPlugin("com.google.devtools.ksp") {
        val kspTasks = provider { tasks.names.filter { it.startsWith("ksp") } }
        tasks.named { it.startsWith("lint") }.configureEach { mustRunAfter(kspTasks) }
    }

    // A disabled task still runs what it depends on, so the wasm test executable's link (a whole-program link in every
    // module with common tests) is switched off with the test task below. compileTestKotlinWasmJs stays, so commonTest
    // keeps compiling for wasm.
    tasks.named { it == "compileTestDevelopmentExecutableKotlinWasmJs" }.configureEach { enabled = false }

    // A source-set group is declared only where the module has sources for it, the Kotlin plugin's own (web, native,
    // apple, ios) included. Each declared group is two more source sets (Main and Test) with their configurations,
    // metadata compilation and per-source-set tasks, and two more modules for an IDE sync to resolve and import; most
    // modules use none of them, and the targets' own source sets then sit directly under commonMain and commonTest.
    fun hasGroup(group: String) = hasSourceSetDir("${group}Main") || hasSourceSetDir("${group}Test")
    val nativeGroups = NATIVE_GROUPS.filter(::hasGroup)

    extensions.configure<KotlinMultiplatformExtension> {
        amazonJdkToolchain(this@applyKmpLibrary)
        (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
            namespace = derivedNamespace
            compileSdk { fromCatalog(this@applyKmpLibrary) }
            minSdk = libs.version("android-minSdk").toInt()
            compilerOptions { jvmTarget.set(JvmTarget.fromTarget("$ANDROID_BYTECODE_LEVEL")) }
            // Host tests only where there is Android-only code for them to run against. Elsewhere they would repeat the
            // JVM run of commonTest over the same code, at the cost of a compilation, its lint analysis and a detekt pass.
            if (hasSourceSetDir("androidMain") || hasSourceSetDir("androidHostTest")) withHostTest {}
        }
        // Only Android needs 17; the JVM target (tests and code shared with the AppView) runs on the toolchain JDK.
        jvm { compilerOptions { jvmTarget.set(JvmTarget.fromTarget(libs.version("jdk"))) } }
        if (ios) {
            iosArm64()
            iosSimulatorArm64()
        }
        // Libraries only need a wasm test environment, and wasm tests are disabled repo-wide. Node rather
        // than browser keeps Compose's browser-test bundling check (it hooks *BrowserTest tasks, and fails
        // for modules without an executable) out of the graph; the app bundles in :webApp's browser target.
        @OptIn(ExperimentalWasmDsl::class) wasmJs { nodejs { testTask { enabled = false } } }

        // Experimental KGP/AGP APIs (re-check on upgrades): the hierarchy-template DSL is the only way to declare the
        // intermediate source sets below, and withAndroid() is how AGP's KMP library target joins a group. This is the
        // Kotlin plugin's default template (KotlinHierarchyTemplate.default) with each of its groups made conditional,
        // and the repo's own groups added.
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        applyHierarchyTemplate {
            withSourceSetTree(KotlinSourceSetTree.main, KotlinSourceSetTree.test)
            common {
                withCompilations { true }
                nativeGroups(nativeGroups)
                if (hasGroup("web")) {
                    group("web") {
                        withJs()
                        withWasmJs()
                    }
                }
                if (hasGroup("commonJvm")) {
                    group("commonJvm") {
                        withJvm()
                        @Suppress("UnstableApiUsage") withAndroid()
                    }
                }
                if (hasGroup("nonWeb")) {
                    group("nonWeb") {
                        @Suppress("UnstableApiUsage") withAndroid()
                        native(nativeGroups)
                        withJvm()
                    }
                }
                if (hasGroup("nonAndroid")) {
                    group("nonAndroid") {
                        native(nativeGroups)
                        withJvm()
                        withJs()
                        withWasmJs()
                    }
                }
                if (hasGroup("nonApple")) {
                    group("nonApple") {
                        withJvm()
                        withJs()
                        withWasmJs()
                        @Suppress("UnstableApiUsage") withAndroid()
                        // TODO add other non-Apple targets here.
                    }
                }
                // Android and iOS: the phones, which record (Bluetooth sensors, core/sensors).
                if (hasGroup("mobile")) {
                    group("mobile") {
                        @Suppress("UnstableApiUsage") withAndroid()
                        native(nativeGroups)
                    }
                }
                // Desktop and web: no GPS recording, only manual entry.
                if (hasGroup("nonMobile")) {
                    group("nonMobile") {
                        withJvm()
                        withJs()
                        withWasmJs()
                    }
                }
            }
        }

        sourceSets.getByName("commonTest").dependencies {
            implementation(kotlin("test"))
            implementation(libs.findLibrary("kotlinx-coroutines-test").get())
        }

        compilerOptions { freeCompilerArgs.addAll(KMP_COMPILER_ARGS) }
    }
}

/** Every KMP module's compiler arguments: expect/actual classes and the repo-wide opt-ins. */
internal val KMP_COMPILER_ARGS = listOf("-Xexpect-actual-classes", OPT_IN_EXPERIMENTAL_TIME, "-opt-in=kotlin.uuid.ExperimentalUuidApi")

/** The Kotlin plugin's default groups over the native targets, outermost first. Every native target here is an iOS one. */
private val NATIVE_GROUPS = listOf("native", "apple", "ios")

/** Declares [groups], each nested in the one before it, as the default template nests `ios` in `apple` in `native`. */
@OptIn(ExperimentalKotlinGradlePluginApi::class)
private fun KotlinHierarchyBuilder.nativeGroups(groups: List<String>) {
    val name = groups.firstOrNull() ?: return
    group(name) {
        when (name) {
            "native" -> withNative()
            "apple" -> withApple()
            else -> withIos()
        }
        nativeGroups(groups.drop(1))
    }
}

/**
 * Puts the native targets in a custom group: through the outermost native group the module declares ([groups]), so that group's shared
 * source set (iosMain, say, and not just the per-target leaves) depends on the custom one and sees its declarations, or directly where the
 * module declares none.
 */
@OptIn(ExperimentalKotlinGradlePluginApi::class)
private fun KotlinHierarchyBuilder.native(groups: List<String>) {
    withNative()
    groups.firstOrNull()?.let { group(it) }
}
