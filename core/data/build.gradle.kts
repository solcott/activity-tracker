plugins { id("activitytracker.data") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreActivityfile)
            api(projects.coreAtproto)
            // The activity domain: recording, publishing, editing, trimming, combining and the upload queue.
            api(projects.coreDataActivity)
            // OpenStreetMap amenities beside places, read only (places/amenities).
            api(projects.coreDataAmenities)
            // Sign-in, the stored session and its cipher, and the account runner.
            api(projects.coreDataAuth)
            // Clubs: members, feeds, stats, discussions, events and moderation.
            api(projects.coreDataClubs)
            // The data export (auth/data-export).
            api(projects.coreDataExport)
            // The feed domain: the timeline, posts, quotes and own-activity search.
            api(projects.coreDataFeed)
            // FeedState and the Local* overlays, which activity writes to and the feed reads through.
            api(projects.coreDataFeedstate)
            // Gear and gear collections.
            api(projects.coreDataGear)
            // Goals: their records, pauses and skips, and progress read from the AppView.
            api(projects.coreDataGoals)
            // Imports saved in the background.
            api(projects.coreDataImportsave)
            // The Inbox: what reached the athlete, how far they've read, and the session's one count.
            api(projects.coreDataInbox)
            // Activity invites.
            api(projects.coreDataInvites)
            // What the athlete hid and reported.
            api(projects.coreDataModeration)
            // The profile domain: profiles, follows, follow requests, blocks, athlete search and training thresholds.
            api(projects.coreDataProfile)
            // The recording journal, paired sensors and record figure tiles.
            api(projects.coreDataRecording)
            // Segments, their boards, names and trail reports.
            api(projects.coreDataSegments)
            // Dive sites.
            api(projects.coreDataSites)
            // Recently used activity types.
            api(projects.coreDataSport)
            // The units the athlete reads in.
            api(projects.coreDataUnits)
            api(projects.coreLocation)
            // Pure models (units, sports, training, charts), which every dependent of this module reads too.
            api(projects.coreModel)
            api(projects.coreSensors)
            api(libs.dataresult)
            // Page, which paged reads return.
            api(libs.dataresult.uistate)
            // PlatformFile, which picked files keep (importsave/) so a save can reopen them after process death.
            api(libs.filekit.core)
            api(libs.room.runtime)

            implementation(libs.kermit)
            implementation(libs.kotlinx.io.core)
        }
        commonTest { kotlin.srcDir("../data-activity/src/sharedTestFixtures/kotlin") }
        commonTest.dependencies {
            implementation(libs.kermit.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.turbine)
        }
    }
}
