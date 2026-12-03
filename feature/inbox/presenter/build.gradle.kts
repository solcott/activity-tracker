plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A request's profile, an invite's Join activity and a club invite's club, which the Inbox opens.
            implementation(projects.featureClubApi)
            implementation(projects.featureInvitesApi)
            implementation(projects.featureProfileApi)
        }
    }
}
