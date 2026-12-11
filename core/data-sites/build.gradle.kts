plugins { id("activitytracker.data") }

// The sites domain (dev/module-boundaries), layer 7 of :core-data's domains: sites of every kind: browsing them, publishing new ones and
// moving the athlete's dive sites. It
// builds on the layers below it and on no other layer-7 domain. :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataActivity)
        }
    }
}
