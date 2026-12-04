plugins { id("activitytracker.feature.ui") }

kotlin {
    sourceSets {
        // Android's Bluetooth permission prompt and the app's system settings page.
        androidMain.dependencies { implementation(libs.androidx.activity.compose) }
    }
}
