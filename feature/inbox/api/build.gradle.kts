plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // An invite's words, shared with Join activity.
            implementation(projects.featureInvitesApi)
        }
    }
}
