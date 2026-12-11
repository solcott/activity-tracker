plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // This week opens the activity showing a met goal's mark (goals/goal-met-marks).
            implementation(projects.featureDetailApi)
        }
    }
}
