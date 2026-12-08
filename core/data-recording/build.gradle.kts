plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The recording journal, paired sensors and record figure tiles (dev/module-boundaries): a bottom layer of :core-data's domains, which
// names
// no other domain. :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataBase)
            api(projects.coreLocation)
            api(projects.coreSensors)

            implementation(libs.kotlinx.datetime)
        }
    }
}
