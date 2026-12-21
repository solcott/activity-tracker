plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The link Share hands on (ui/share-link).
            implementation(projects.appLinks)
            // Screens the profile opens: the Inbox, starred segments and settings.
            implementation(projects.featureClubApi)
            implementation(projects.featureInboxApi)
            // Bring in all opens the batch import of other apps' workouts (feed/formy-adoption).
            implementation(projects.featureRecordApi)
            implementation(projects.featureSegmentApi)
            implementation(projects.featureSettingsApi)
            // The pyramid's routes open their route pages (climbing/route-ticks).
            implementation(projects.featureSiteApi)
        }
    }
}
