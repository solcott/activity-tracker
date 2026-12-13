plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Verified organizations opens a vouched club's page (clubs/delegated-verification).
            implementation(projects.featureClubApi)
            // The gear list and the blocked and muted lists, which a search's matches open.
            implementation(projects.featureGearApi)
            // Moderation, which Settings opens full width; its pages come from the UI's rows.
            implementation(projects.featureModerationApi)
            implementation(projects.featureProfileApi)
            // Bring in all opens the batch import of other apps' workouts (feed/formy-adoption).
            implementation(projects.featureRecordApi)
            // Sensors, a page of its own feature, which the list opens on phones.
            implementation(projects.featureSensorsApi)
        }
    }
}
