plugins { id("activitytracker.feature.ui") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Dragging a collection's items into order.
            implementation(libs.reorderable)
        }
    }
}
