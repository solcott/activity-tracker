plugins { id("activitytracker.data") }

// FeedState and the Local* overlays it lays over the feed's reads (dev/module-boundaries): the bottom layer of :core-data's domains,
// which names no other domain. :core-data's activity domain writes to it and its feed reads through it, and :core-data exposes this
// module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime.annotation)
        }
        commonTest.dependencies { implementation(libs.turbine) }
    }
}
