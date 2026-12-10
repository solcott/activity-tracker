plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Screens a site opens: a dive at it, a dive's photos and a Regular's profile.
            implementation(projects.featureDetailApi)
            implementation(projects.featureMediaApi)
            implementation(projects.featureProfileApi)
        }
    }
}
