plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Share's link on the segment and trail pages, and the screens a signed-out page opens (ui/share-link).
            implementation(projects.appLinks)
            // A steward's club and its work day (segments/trail-updates), and the clubs a report may be posted for.
            implementation(projects.featureClubApi)
            // Screens a segment opens: an effort's activity, a leaderboard row's profile, and a steward's club.
            implementation(projects.featureDetailApi)
            // The athlete's time goal on the segment, and the goal screens it opens (goals/goal-marks).
            implementation(projects.featureGoalsApi)
            implementation(projects.featureProfileApi)
            // What a crag's and a spot's reports say, whose list and photos are drawn as a segment's (sites/crags).
            implementation(projects.featureSiteApi)
        }
    }
}
