plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A place is a trail or road as segment browse rows it, or a site, and each feature words its own.
            api(projects.featureSegmentApi)
            api(projects.featureSiteApi)
        }
    }
}
