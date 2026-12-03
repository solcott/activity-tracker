plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The recording's rows open these features' screens.
            implementation(projects.featureDetailApi)
            implementation(projects.featureInvitesApi)
            implementation(projects.featureTrimApi)
        }
    }
}
