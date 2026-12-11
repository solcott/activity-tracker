plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The feed's State holds the feed filter, and its UI embeds the filter's screen.
            api(projects.featureFeedfilterApi)
            // The feed's head shows the athlete's goal tiles (goals/goals-page).
            api(projects.featureGoalsApi)
            // Others' posts (feed/posts) can be reported from the feed.
            api(projects.featureReportApi)
        }
    }
}
