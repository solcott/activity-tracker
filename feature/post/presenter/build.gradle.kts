plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The link Share hands on (ui/share-link).
            implementation(projects.appLinks)
            // The post's comments, on their own screen.
            implementation(projects.featureCommentsApi)
        }
    }
}
