plugins { id("activitytracker.feature.ui") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.featureSegmentApi)
            // SegmentBrowseScreen and SiteBrowseScreen, which the tab shows in its Segments and Dive sites modes.
            implementation(projects.featureSiteApi)
        }
    }
}
