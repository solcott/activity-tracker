plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Screens the profile opens: the Inbox, starred segments and settings.
            implementation(projects.featureInboxApi)
            implementation(projects.featureSegmentApi)
            implementation(projects.featureSettingsApi)
        }
    }
}
