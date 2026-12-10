plugins {
    id("activitytracker.kmp.compose")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The strings and drawables live in :ui-resources, whose Res keeps this module's old package, so this module must not generate its own.
compose.resources { generateResClass = never }

// UI tests (AppPreview and :app-fixtures' samples), and Skia for tests that encode images (PhotoCompressionTest).
composeUiTests { jvm = true }

kotlin {
    optInSubCircuit()
    sourceSets {
        commonMain.dependencies {
            // api: the platform graphs here and in :desktopApp and :webApp extend AppGraph, and the shells use NetworkConfigs.
            api(projects.appGraph)

            // GearChoices, which the record, import and edit presenters inject.
            implementation(projects.appCommonPresenter)
            implementation(projects.appCommonUi)
            implementation(projects.coreData)
            // Every feature's modules, so the platform Metro graphs here aggregate their presenter and UI factories.
            FeatureModuleKind.entries.forEach { kind -> featureModules(kind).forEach { implementation(project(it)) } }
            implementation(projects.uiDesignsystem)
            implementation(projects.uiResources)
            implementation(libs.circuit.foundation)
            implementation(libs.circuit.runtime)
            implementation(libs.circuit.serialization)
            implementation(libs.circuitx.gesture.navigation)
            implementation(libs.circuitx.subcircuit)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.compose.material.icons.core)
            implementation(libs.compose.material3.adaptive)
            implementation(libs.compose.material3.adaptive.layout)
            implementation(libs.filekit.dialogs.compose)
            implementation(libs.vico.multiplatform)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.browser)
            implementation(libs.coil.network.httpengine)
            implementation(libs.maplibre.compose)
            // Vulkan, like desktop off macOS and MapLibre Android's default. Tested on the arm64 emulator and a Pixel 9 Pro XL. It costs
            // about 3 MB more per ABI than OpenGL, mostly the glslang shader compiler (see BACKLOG.md).
            runtimeOnly(libs.maplibre.compose.runtime.vulkan.android)
        }
        wasmJsMain.dependencies { implementation(libs.kotlinx.browser) }
        jvmTest.dependencies {
            // FeedFilterThroughHostTest runs the real filter bar over the shared session fixture.
            implementation(projects.appCommonPresenterTesting)
            implementation(projects.appFixtures)
            // LoginThroughHostTest runs the real sign-in presenter through the presenter host.
            implementation(libs.kermit)
            implementation(libs.ktor.client.mock)
        }
    }
}

// ScreenshotCoverageTest reads :androidApp's screenshot sources and the feature UI modules' sources, so a removed screenshot file or a
// new feature UI reruns it.
tasks.named<Test>("jvmTest") {
    inputs.dir(isolated.rootProject.projectDirectory.dir("androidApp/src/screenshotTest")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .files(isolated.rootProject.projectDirectory.dir("feature").asFileTree.matching { include("*/ui/src/commonMain/**") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("featureUiSources")
}
