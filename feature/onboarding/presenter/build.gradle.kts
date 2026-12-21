plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A suggestion's profile, which a row opens.
            implementation(projects.featureProfileApi)
        }
    }
}
