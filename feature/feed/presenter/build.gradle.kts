plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Your goals at the head of the feed open the Goals page and each goal (goals/goals-page).
            implementation(projects.featureGoalsApi)
            // Screens the feed opens: recording, manual entry and import, and the upload queue.
            implementation(projects.featureRecordApi)
            implementation(projects.featureUploadsApi)
        }
    }
}
