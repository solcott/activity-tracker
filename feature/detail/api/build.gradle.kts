plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The signed-out page's viewer and sign-in reasons (feed/signed-out-pages).
            api(projects.featureLoginApi)
            // ActivityDetailState holds report's Reporting.
            api(projects.featureReportApi)
        }
    }
}
