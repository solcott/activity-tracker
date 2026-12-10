// A contract module like every feature's API module: exported to Swift whole and held to strict stability (dev/ios-swift-interop).
plugins { id("activitytracker.module.api") }

// Contracts several features share: UiError, the route and visibility types, the details-form and gear-picker fields, history
// dates, the activity page (detail's, and record's import preview), the activity-list events and the place-name sheet. Feature API modules
// build on these;
// nothing here belongs to one feature.
kotlin {
    sourceSets {
        commonMain.dependencies {
            // The pure models and value types the contracts carry; never :core-data or :core-atproto (dev/module-boundaries).
            api(projects.coreModel)
            // A State holds its text fields' state, which the presenter owns: the app's TextFieldState, which is Compose's off iOS.
            api(projects.coreTextfield)
            // UiError's reason.
            api(libs.dataresult)
            api(libs.kotlinx.io.bytestring)
        }
    }
}
