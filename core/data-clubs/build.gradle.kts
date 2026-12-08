plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The clubs domain (dev/module-boundaries), layer 7 of :core-data's domains: clubs, their members, feeds, stats, discussions, events,
// moderation and club sign-ins. It builds on the layers below it and on no other layer-7 domain. :core-data exposes this module to its
// dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataAuth)
            api(projects.coreDataBase)
            api(projects.coreDataFeed)
            api(projects.coreDataFeedstate)

            implementation(libs.kotlinx.datetime)
        }
    }
}
