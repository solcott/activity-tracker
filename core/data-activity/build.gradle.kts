plugins { id("activitytracker.data") }

// The activity domain (dev/module-boundaries), layer 3 of :core-data's domains: recording, importing, publishing, editing, trimming and
// combining activities, their privacy zones and the upload queue. It builds on the base and the bottom layer and names no domain above it:
// what a higher domain adds is contributed through the hooks it declares. :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreActivityfile)
            api(projects.coreDataAuth)
            api(projects.coreDataFeedstate)
            api(projects.coreLocation)

            implementation(libs.compose.runtime.annotation)
            implementation(libs.kotlin.retry)
        }
        // Trim fixtures that :core-data's own tests (which need its FakeAthletePds) read too, compiled into each module's tests.
        commonTest { kotlin.srcDir("src/sharedTestFixtures/kotlin") }
        commonTest.dependencies {
            implementation(libs.kermit.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.turbine)
        }
    }
}
