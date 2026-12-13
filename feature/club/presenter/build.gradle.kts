plugins { id("activitytracker.feature.presenter") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A club's members open their profiles; the Clubs tab's Invites row opens the Inbox, where club invites wait.
            // A discussion thread opens what it shares: an activity, a segment or a dive site.
            implementation(projects.featureDetailApi)
            // A club goal opens its page and owners and admins set one (goals/club-goals).
            implementation(projects.featureGoalsApi)
            implementation(projects.featureInboxApi)
            implementation(projects.featureProfileApi)
            implementation(projects.featureSegmentApi)
            // Manage club's Verified organizations (clubs/delegated-verification).
            implementation(projects.featureSettingsApi)
            implementation(projects.featureSiteApi)
        }
    }
}
