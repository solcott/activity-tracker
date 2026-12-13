plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The wide feed's side column opens club events and clubs, and hands Find athletes' query to Search (feed/feed-cards).
            implementation(projects.featureClubApi)
            // Your goals at the head of the feed open the Goals page and each goal (goals/goals-page).
            implementation(projects.featureGoalsApi)
            // Screens the feed opens: recording, manual entry and import, and the upload queue.
            implementation(projects.featureRecordApi)
            implementation(projects.featureSearchApi)
            implementation(projects.featureUploadsApi)
        }
    }
}
