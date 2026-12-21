plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // An organization's latest updates are Our trails' rows (clubs/organization-accounts).
            api(projects.featureClubApi)
            // ProfileState holds the athlete's goals for the Goals card (goals/goals-page).
            api(projects.featureGoalsApi)
            // A profile shared signed out names its viewer and asks to sign in with why (profile/signed-out-profile).
            api(projects.featureLoginApi)
            // ProfileState holds report's Reporting.
            api(projects.featureReportApi)
        }
    }
}
