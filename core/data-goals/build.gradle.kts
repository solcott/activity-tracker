plugins { id("activitytracker.data") }

// The goals domain (dev/module-boundaries), layer 8 of :core-data's domains, above the eight independent ones: goals read activities now,
// and with later changes segments, profile thresholds and clubs. It builds on the layers below it. :core-data exposes this module to its
// dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataClubs)
            api(projects.coreDataFeedstate)

            implementation(libs.compose.runtime.annotation)
        }
    }
}
