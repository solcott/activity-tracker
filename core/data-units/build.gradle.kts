plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// The units domain (dev/module-boundaries), layer 6 of :core-data's domains: the athlete's units, read from their profile and kept on the
// device. It builds on the profile domain; invites and segments build on it. :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataBase)
            api(projects.coreDataProfile)

            implementation(libs.kotlin.retry)
        }
    }
}
