plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A request's profile and an invite's Join activity, which the Inbox opens.
            implementation(projects.featureInvitesApi)
            implementation(projects.featureProfileApi)
        }
    }
}
