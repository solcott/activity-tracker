plugins { id("activitytracker.data") }

// The clubs domain (dev/module-boundaries), layer 7 of :core-data's domains: clubs, their members, feeds, stats, discussions, events,
// moderation and club sign-ins. It builds on the layers below it and on no other layer-7 domain. :core-data exposes this module to its
// dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataAuth)
            api(projects.coreDataFeed)
            api(projects.coreDataFeedstate)
            // A club's name is checked against reservations as the profile's is (identity/reserved-names).
            implementation(projects.coreDataProfile)
        }
    }
}
