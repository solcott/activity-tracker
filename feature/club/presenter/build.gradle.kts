plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A club's members open their profiles.
            implementation(projects.featureProfileApi)
        }
    }
}
