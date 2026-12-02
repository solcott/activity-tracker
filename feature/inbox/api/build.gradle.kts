plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // An invite's words, shared with Join activity, and a club invite's, shared with the club screens.
            implementation(projects.featureClubApi)
            implementation(projects.featureInvitesApi)
        }
    }
}
