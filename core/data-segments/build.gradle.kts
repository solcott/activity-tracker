plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The segments domain (dev/module-boundaries), layer 7 of :core-data's domains: segments, their tracks, efforts, boards, names and trail
// reports, and segment and grouping preferences. It builds on the layers below it and on no other layer-7 domain. :core-data exposes this
// module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataAuth)
            api(projects.coreDataBase)
            api(projects.coreDataFeed)
            api(projects.coreDataFeedstate)
            api(projects.coreDataProfile)
            api(projects.coreDataUnits)

            implementation(libs.compose.runtime.annotation)
            implementation(libs.kotlinx.datetime)
        }
    }
}
