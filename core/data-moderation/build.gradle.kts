plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// What the athlete has hidden and reported (dev/module-boundaries): a bottom layer of :core-data's domains, which names no other domain.
// :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataBase)

            implementation(libs.kotlinx.datetime)
        }
    }
}
