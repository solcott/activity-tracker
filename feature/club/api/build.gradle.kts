plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // ClubThreadState holds report's Reporting, for its comments.
            api(projects.featureReportApi)
            // Our trails' status sheet holds the trail report sheet's tag toggles and photo choices (segments/trail-updates).
            api(projects.featureSegmentApi)
            // The This week card's club goal rows say what the goals feature's texts say (goals/club-goals).
            implementation(projects.featureGoalsApi)
        }
    }
}
