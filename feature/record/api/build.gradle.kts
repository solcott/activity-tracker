plugins { id("activitytracker.feature.api") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The Sensors sheet the status pill opens (record/sensors).
            api(projects.featureSensorsApi)
            // TrimOffer's texts are the trim screen's (feed/activity-trim).
            api(projects.featureTrimApi)
        }
    }
}
