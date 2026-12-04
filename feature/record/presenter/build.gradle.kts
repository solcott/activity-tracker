plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // ActivityDetailScreen, which a saved activity opens.
            implementation(projects.featureDetailApi)
            // Training zones, which the heart rate zones card opens when none are set.
            implementation(projects.featureSettingsApi)
            // UploadsScreen, which a saved batch opens.
            implementation(projects.featureUploadsApi)
        }
    }
}
