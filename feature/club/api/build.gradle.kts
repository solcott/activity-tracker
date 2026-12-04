plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // ClubThreadState holds report's Reporting, for its comments.
            api(projects.featureReportApi)
        }
    }
}
