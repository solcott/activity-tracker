plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The recording's rows open these features' screens.
            implementation(projects.featureDetailApi)
            implementation(projects.featureInvitesApi)
            // Add a missing route opens the Add route form, which hands its route back through RoutePicks.
            implementation(projects.featureSiteApi)
            implementation(projects.featureTrimApi)
        }
    }
}
