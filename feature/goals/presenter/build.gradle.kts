plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // This week opens the activity showing a met goal's mark (goals/goal-met-marks).
            implementation(projects.featureDetailApi)
            // A club goal's page opens a rider's profile (goals/club-goals).
            implementation(projects.featureProfileApi)
        }
    }
}
