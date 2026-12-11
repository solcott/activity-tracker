plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // ProfileState holds the athlete's goals for the Goals card (goals/goals-page).
            api(projects.featureGoalsApi)
            // ProfileState holds report's Reporting.
            api(projects.featureReportApi)
        }
    }
}
