plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The export domain (dev/module-boundaries), layer 7 of :core-data's domains: the athlete's records and files streamed
// into a ZIP archive on every target. It builds on the layers below it and on no other layer-7 domain. :core-data exposes this module to
// its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataAuth)
            api(projects.coreDataBase)
            api(libs.filekit.core)

            implementation(libs.kmp.zip)
            implementation(libs.kmp.zip.kotlinx)
            implementation(libs.kotlin.retry)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.io.core)
            implementation(libs.kotlinx.serialization.json.io)
        }
    }
}
