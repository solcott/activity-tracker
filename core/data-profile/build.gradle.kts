plugins { id("activitytracker.data") }

// The profile domain (dev/module-boundaries), layer 5 of :core-data's domains: the athlete's own profile and its private details, follows
// and follow requests, blocks, athlete search and training thresholds. It builds on the activity domain and names no domain above it.
// :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataAuth)
            api(projects.coreDataFeedstate)

            implementation(libs.kotlin.retry)
        }
    }
}
