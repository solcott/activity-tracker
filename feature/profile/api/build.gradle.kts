plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // An organization's latest updates are Our trails' rows (clubs/organization-accounts).
            api(projects.featureClubApi)
            // ProfileState holds the athlete's goals for the Goals card (goals/goals-page).
            api(projects.featureGoalsApi)
            // ProfileState holds report's Reporting.
            api(projects.featureReportApi)
        }
    }
}
