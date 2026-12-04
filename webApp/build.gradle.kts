import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("activitytracker.kmp.web")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.metro)
}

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
            implementation(projects.featureClubPresenter)
            implementation(projects.featureClubUi)
            implementation(projects.featureCommentsPresenter)
            implementation(projects.featureCommentsUi)
            implementation(projects.featureDetailPresenter)
            implementation(projects.featureDetailUi)
            implementation(projects.featureDivesitePresenter)
            implementation(projects.featureDivesiteUi)
            implementation(projects.featureEditPresenter)
            implementation(projects.featureEditUi)
            implementation(projects.featureFeedPresenter)
            implementation(projects.featureFeedUi)
            implementation(projects.featureFeedfilterPresenter)
            implementation(projects.featureFeedfilterUi)
            implementation(projects.featureGearPresenter)
            implementation(projects.featureGearUi)
            implementation(projects.featureInboxPresenter)
            implementation(projects.featureInboxUi)
            implementation(projects.featureInvitesPresenter)
            implementation(projects.featureInvitesUi)
            implementation(projects.featureLoginPresenter)
            implementation(projects.featureLoginUi)
            implementation(projects.featureMapPresenter)
            implementation(projects.featureMapUi)
            implementation(projects.featureMediaPresenter)
            implementation(projects.featureMediaUi)
            implementation(projects.featureModerationPresenter)
            implementation(projects.featureModerationUi)
            implementation(projects.featurePostPresenter)
            implementation(projects.featurePostUi)
            implementation(projects.featureProfilePresenter)
            implementation(projects.featureProfileUi)
            implementation(projects.featureRecordPresenter)
            implementation(projects.featureRecordUi)
            implementation(projects.featureReportPresenter)
            implementation(projects.featureReportUi)
            implementation(projects.featureSearchPresenter)
            implementation(projects.featureSearchUi)
            implementation(projects.featureSegmentPresenter)
            implementation(projects.featureSegmentUi)
            implementation(projects.featureSensorsPresenter)
            implementation(projects.featureSensorsUi)
            implementation(projects.featureSettingsPresenter)
            implementation(projects.featureSettingsUi)
            implementation(projects.featureTrimPresenter)
            implementation(projects.featureTrimUi)
            implementation(projects.featureUploadsPresenter)
            implementation(projects.featureUploadsUi)
            implementation(projects.uiResources)
            // The back stack the browser's history follows (ui/web-history).
            implementation(libs.circuit.foundation)
            implementation(libs.circuit.runtime)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
            // Route maps (ActivityMap and the others in :app-common-ui), drawn by MapLibre GL JS through Compose's WebGL target.
            implementation(libs.maplibre.compose)
        }
    }
}

// One link of the app, so check (and CI) proves the web app still links. Nothing else in check needs the executable.
tasks.named("check") { dependsOn("compileDevelopmentExecutableKotlinWasmJs") }
