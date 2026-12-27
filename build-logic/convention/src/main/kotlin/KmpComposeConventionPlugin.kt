import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Adds Compose Multiplatform on top of [KmpLibraryConventionPlugin]'s setup, without its iOS targets: a Compose UI module builds for
 * Android, desktop and web only, since the iOS app draws natively and links no Compose UI (ui/ios-native-shell). Includes Compose resources
 * (`src/commonMain/composeResources`, read through the generated `Res` in `<namespace>.resources`). A module that renders its UI in tests
 * turns on `composeUiTests { jvm = true }`, which gives `jvmTest` Compose's UI test library.
 */
class KmpComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            applyKmpLibrary(ios = false)
            pluginManager.apply("org.jetbrains.compose")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            val uiTests = extensions.create<ComposeUiTestsExtension>("composeUiTests").apply { jvm.convention(false) }

            extensions.configure<KotlinMultiplatformExtension> {
                // AGP's KMP library target packages no Android resources unless asked, and Compose resources ride on them.
                (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                    androidResources { enable = true }
                }
                sourceSets.getByName("commonMain").dependencies {
                    implementation(libs.findLibrary("compose-runtime").get())
                    implementation(libs.findLibrary("compose-foundation").get())
                    implementation(libs.findLibrary("compose-ui").get())
                    implementation(libs.findLibrary("compose-material3").get())
                    implementation(libs.findLibrary("compose-components-resources").get())
                }
                // Skia's native libraries come with Compose UI itself.
                val uiTestLibrary = libs.findLibrary("compose-ui-test").get()
                configurations.named("jvmTestImplementation") {
                    dependencies.addAllLater(uiTests.jvm.map { on -> if (on) listOf(uiTestLibrary.get()) else emptyList() })
                }
            }
            (extensions.getByType<ComposeExtension>() as ExtensionAware).extensions.configure<ResourcesExtension> {
                packageOfResClass = "$derivedNamespace.resources"
            }
        }
}

/** `composeUiTests { }` in a module script. */
interface ComposeUiTestsExtension {
    /** Whether `jvmTest` renders UI, with Compose's UI test library. */
    val jvm: Property<Boolean>
}
