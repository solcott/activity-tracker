plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The importsave domain (dev/module-boundaries), layer 7 of :core-data's domains: imports saved in the background, and the picked files
// they keep so a save can reopen them after process death. It builds on the layers below it and on no other layer-7 domain. :core-data
// exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
            api(projects.coreDataAuth)
            api(projects.coreDataBase)
            api(libs.filekit.core)

            implementation(libs.kotlinx.io.core)
        }
        commonTest.dependencies { implementation(libs.kermit.test) }
    }
}
