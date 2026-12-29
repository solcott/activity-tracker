import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("activitytracker.kmp.web")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.metro)
    id("activitytracker.native.oauth")
}

allowZoomImageSkiko()

// Web application shell (the wasmJs counterpart of :androidApp / iosApp): owns the Metro graph,
// main(), index.html and dev-server config. Shared UI and web actuals live in :composeApp.
kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("webApp")
        // Dev-server host, port (PORT env) and headers are set in webpack.config.d/devserver.js.
        browser { commonWebpackConfig { outputFileName = "webApp.js" } }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.dependencies {
            // The graph is generated here, so every module that contributes bindings must be on the
            // classpath.
            // GearChoices, which the record, import and edit presenters inject.
            implementation(projects.appCommonPresenter)
            // The place-name sheet's UI factory.
            implementation(projects.appCommonUi)
            implementation(projects.composeApp)
            implementation(projects.coreData)
            // Every feature's presenters and UIs, so the graph here aggregates their factories.
            listOf(FeatureModuleKind.PRESENTER, FeatureModuleKind.UI).forEach { kind ->
                featureModules(kind).forEach { implementation(project(it)) }
            }
            implementation(projects.uiResources)
            // The back stack the browser's history follows (ui/web-history).
            implementation(libs.circuit.foundation)
            implementation(libs.circuit.runtime)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
            // Route maps (ActivityMap and the others in :app-common-ui), drawn by MapLibre's WebAssembly engine through Compose's WebGL
            // target.
            implementation(libs.maplibre.compose)
            // The browser's Back runs the page's own (ui/web-history).
            implementation(libs.navigationevent.compose)
        }
    }
}

// One link of the app, so check (and CI) proves the web app still links. Nothing else in check needs the executable, and fastCheck
// leaves it out with every other wasm compilation.
addToFullCheck("compileDevelopmentExecutableKotlinWasmJs")

// index.html's link card names its image by the AppView's public URL (feed/link-previews), this build's like every client's.
tasks.named<ProcessResources>("wasmJsProcessResources") {
    val appviewPublicUrl = nativeOAuth.appviewPublicUrl
    inputs.property("appviewPublicUrl", appviewPublicUrl)
    filesMatching("index.html") { filter { line -> line.replace("@APPVIEW_PUBLIC_URL@", appviewPublicUrl.get().trimEnd('/')) } }
}
