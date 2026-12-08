plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The invites domain (dev/module-boundaries), layer 7 of :core-data's domains: inviting people to an activity, and accepting or declining
// an invite. It builds on the layers below it and on no other layer-7 domain. :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataBase)
            api(projects.coreDataFeed)
            api(projects.coreDataUnits)
        }
    }
}
