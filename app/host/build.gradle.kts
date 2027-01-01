plugins { id("activitytracker.module.presenter") }

// The presenter host (dev/presenter-host): runs screens' presenters with no UI attached and owns the navigation stacks they drive, so
// a native UI can draw their states, and holds the session logic both shells share (the session mode, the session's background work,
// the tabs). Compose runtime and no UI, so it takes the presenter convention, and it sees features only through their API modules: it gets
// presenters from the app's graph, never from a module it depends on (dev/module-boundaries).
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.appCommonApi)
            // Links (ui/deep-links) are in LinkRequests' and sessionHostOf's signatures.
            api(projects.appLinks)
            api(projects.coreData)
            // LinkRequests is the login screen's WaitingLinks (auth/oauth-session).
            api(projects.featureLoginApi)
            // Navigator, Screen and CircuitUiState are in the host's signatures.
            api(libs.circuit.runtime)
            // A sub-screen's state and outer events are in HostSubRecord's signatures.
            api(libs.circuitx.subcircuit)

            // The screens the host names: the tabs' roots, the flows that take the whole window, and what a request opens.
            implementation(projects.coreLocation)
            implementation(projects.featureClubApi)
            implementation(projects.featureEditApi)
            implementation(projects.featureExploreApi)
            implementation(projects.featureFeedApi)
            implementation(projects.featureMapApi)
            implementation(projects.featureMediaApi)
            implementation(projects.featureOnboardingApi)
            implementation(projects.featureProfileApi)
            implementation(projects.featureRecordApi)
            implementation(projects.featureSearchApi)
            implementation(projects.featureSegmentApi)
            implementation(projects.featureSettingsApi)
            implementation(projects.featureTrimApi)
            implementation(libs.kotlinx.collections.immutable)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.molecule.runtime)
        }
        commonTest.dependencies { implementation(projects.featureDetailApi) }
    }
}
