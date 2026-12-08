plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreActivityfile)
            api(projects.coreAtproto)
            // The database, the outbox and the session's clients, which every repository here builds on.
            // The activity domain: recording, publishing, editing, trimming, combining and the upload queue.
            api(projects.coreDataActivity)
            // Sign-in, the stored session and its cipher, and the account runner.
            api(projects.coreDataAuth)
            api(projects.coreDataBase)
            // The feed domain: the timeline, posts, quotes and own-activity search.
            api(projects.coreDataFeed)
            // FeedState and the Local* overlays, which activity writes to and the feed reads through.
            api(projects.coreDataFeedstate)
            // What the athlete hid and reported.
            api(projects.coreDataModeration)
            // The profile domain: profiles, follows, follow requests, blocks, athlete search and training thresholds.
            api(projects.coreDataProfile)
            // The recording journal, paired sensors and record figure tiles.
            api(projects.coreDataRecording)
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

            implementation(libs.compose.runtime.annotation)
            implementation(libs.kermit)
            // Data export (auth/data-export): streamed ZIP64 archives on every target, records staged as JSON.
            implementation(libs.kmp.zip)
            implementation(libs.kmp.zip.kotlinx)
            implementation(libs.kotlin.retry)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.io.core)
            implementation(libs.kotlinx.serialization.json.io)
        }
        nonWebMain {
            dependencies {
                implementation(libs.cryptography.core)
                implementation(libs.sqlite.bundled)
            }
        }
        // The desktop app's secret key lives in the OS credential store (DesktopSecretCipher).
        jvmMain.dependencies { implementation(libs.java.keyring) }
        wasmJsMain.dependencies { implementation(projects.webSqliteWorker) }
        commonTest { kotlin.srcDir("../data-activity/src/sharedTestFixtures/kotlin") }
        commonTest.dependencies {
            implementation(libs.kermit.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.turbine)
        }
    }
}
