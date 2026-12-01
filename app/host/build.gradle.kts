plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.metro)
}

// The presenter host (dev/presenter-host): runs screens' presenters with no UI attached and owns the navigation stacks they drive, so
// a native UI can draw their states, and holds the session logic both shells share (the session mode, the session's background work,
// the tabs). Compose runtime and no UI, like a presenter module, and it sees features only through their API modules: it gets
// presenters from the app's graph, never from a module it depends on (dev/module-boundaries).
kotlin {
    // SubCircuit is experimental, opted in module-wide as in the feature conventions: the host runs sub-screens' presenters.
    compilerOptions { optIn.add("com.slack.circuit.subcircuit.ExperimentalSubCircuitApi") }
    sourceSets {
        commonMain.dependencies {
            api(projects.appCommonApi)
            // Links (ui/deep-links) are in LinkRequests' and sessionHostOf's signatures.
            api(projects.appLinks)
            api(projects.coreData)
            // Navigator, Screen and CircuitUiState are in the host's signatures.
            api(libs.circuit.runtime)
            // A sub-screen's state and outer events are in HostSubRecord's signatures.
            api(libs.circuitx.subcircuit)

            // The screens the host names: the tabs' roots, the flows that take the whole window, and what a request opens.
            implementation(projects.coreLocation)
            implementation(projects.featureClubApi)
            implementation(projects.featureEditApi)
            implementation(projects.featureFeedApi)
            implementation(projects.featureLoginApi)
            implementation(projects.featureMapApi)
            implementation(projects.featureMediaApi)
            implementation(projects.featureProfileApi)
            implementation(projects.featureRecordApi)
            implementation(projects.featureSearchApi)
            implementation(projects.featureSegmentApi)
            implementation(projects.featureSettingsApi)
            implementation(projects.featureTrimApi)
            implementation(libs.circuit.retained)
            implementation(libs.circuit.runtime.presenter)
            implementation(libs.compose.runtime)
            implementation(libs.compose.runtime.saveable)
            implementation(libs.kotlinx.collections.immutable)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.molecule.runtime)
        }
        commonTest.dependencies { implementation(projects.featureDetailApi) }
        jvmTest.dependencies { implementation(libs.turbine) }
    }
}
