plugins { id("activitytracker.feature.ui") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Create club's avatar and cover pickers.
            implementation(libs.filekit.dialogs.compose)
        }
    }
}
