plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The link Share hands on (ui/share-link).
            implementation(projects.appLinks)
            // Screens the activity opens: its club event, its comments, editing, gear, adding people, the route map and gallery, profiles,
            // adding a
            // recording, segments
            // and training zones.
            implementation(projects.featureClubApi)
            implementation(projects.featureCommentsApi)
            implementation(projects.featureEditApi)
            implementation(projects.featureGearApi)
            implementation(projects.featureInvitesApi)
            implementation(projects.featureMapApi)
            implementation(projects.featureMediaApi)
            implementation(projects.featureProfileApi)
            implementation(projects.featureRecordApi)
            implementation(projects.featureSegmentApi)
            implementation(projects.featureSettingsApi)
            implementation(projects.featureSiteApi)
            implementation(projects.featureTrimApi)
        }
    }
}
