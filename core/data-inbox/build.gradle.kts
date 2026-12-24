plugins { id("activitytracker.data") }

// The Inbox domain (dev/module-boundaries), layer 8 of :core-data's domains beside goals: what's new for the athlete, how far they've read,
// and one count over the follow requests, invites and club reports that the independent domains below it hold. :core-data exposes this
// module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataAuth)
            api(projects.coreDataClubs)
            api(projects.coreDataInvites)
            api(projects.coreDataProfile)

            implementation(libs.kermit)
        }
    }
}
