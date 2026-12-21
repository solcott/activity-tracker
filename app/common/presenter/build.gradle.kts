plugins { id("activitytracker.module.presenter") }

// Presenter helpers several features share: rememberSingleFlight, content-state seeds, an activity's route for making a place from it
// and its check-then-publish flight, the details form, the gear picker's choices,
// the activity page's builder, new-activity visibility, the activity-list event sink, reporting and revealing, and the place-name sheet's
// presenter. Compose runtime and no UI,
// like every presenter module.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.appCommonApi)
            // The repositories its helpers take (DetailsForm, GearChoices, the sinks), in their public signatures.
            api(projects.coreData)
            // Both sinks open the Comments screen from a card's comment count (feed/feed-cards).
            api(projects.featureCommentsApi)
            // The activity-list sink opens the activity, the gallery and profiles.
            api(projects.featureDetailApi)
            // SignedOutLinks asks to sign in from a signed-out page (feed/signed-out-pages).
            api(projects.featureLoginApi)
            api(projects.featureMediaApi)
            // The post sink opens the post page (feed/post-page).
            api(projects.featurePostApi)
            api(projects.featureProfileApi)
            // rememberReporting builds report's Reporting.
            api(projects.featureReportApi)
            // The Bluesky glimpse's See all (graph/bluesky-suggestions).
            api(projects.featureSearchApi)
            // The post sink opens the segment or dive site a shared proposal names (feed/posts).
            api(projects.featureSegmentApi)
            api(projects.featureSiteApi)

            // SignedOutLinks opens a page's signed-out twin.
            implementation(projects.appLinks)
            implementation(libs.circuitx.subcircuit)
        }
        commonTest.dependencies { implementation(libs.circuit.test) }
        jvmTest.dependencies { implementation(libs.kermit) }
    }
}
