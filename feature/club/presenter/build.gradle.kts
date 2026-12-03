plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A club's members open their profiles; the Clubs tab's Invites row opens the Inbox, where club invites wait.
            implementation(projects.featureInboxApi)
            implementation(projects.featureProfileApi)
        }
    }
}
