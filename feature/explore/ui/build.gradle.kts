plugins { id("activitytracker.feature.ui") }

kotlin {
    sourceSets {
        jvmTest.dependencies {
            // Back, as the window sends it, to close the chosen place's card.
            implementation(libs.navigationevent.compose)
        }
    }
}
