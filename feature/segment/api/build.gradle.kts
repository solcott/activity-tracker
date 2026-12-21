plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A segment or trail shared signed out names its viewer and asks to sign in with why (segments/signed-out-segment-pages).
            api(projects.featureLoginApi)
            // TrailReportsState and TrailPhotosState hold report's Reporting.
            api(projects.featureReportApi)
        }
    }
}
