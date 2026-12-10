plugins { id("activitytracker.data") }

// The feed domain (dev/module-boundaries), layer 4 of :core-data's domains: the timeline, posts and quotes, and searching the athlete's own
// activities. It reads through FeedState, builds on the activity domain and names no domain above it. :core-data exposes this module to its
// dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataFeedstate)
        }
    }
}
