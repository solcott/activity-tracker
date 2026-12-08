plugins {
    id("activitytracker.kmp.library")
    // Exported to Swift whole, like every feature's API module (dev/ios-swift-interop).
    id("activitytracker.swift.contract")
    alias(libs.plugins.kotlin.compose)
}

// Contracts several features share: UiError, the route and visibility types, the details-form and gear-picker fields, history
// dates, the activity page (detail's, and record's import preview), the activity-list events and the place-name sheet. Feature API modules
// build on these;
// nothing here belongs to one feature.
composeStability { strictClasses.set(true) }

kotlin {
    // SubCircuit is experimental, opted in module-wide as in the feature conventions.
    compilerOptions { optIn.add("com.slack.circuit.subcircuit.ExperimentalSubCircuitApi") }
    sourceSets {
        commonMain.dependencies {
            // The pure models and value types the contracts carry; never :core-data or :core-atproto (dev/module-boundaries).
            api(projects.coreModel)
            // A State holds its text fields' state, which the presenter owns: the app's TextFieldState, which is Compose's off iOS.
            api(projects.coreTextfield)
            // Only for Screen: the SettingsPage marker that settings' pages in several features carry.
            api(libs.circuit.runtime)
            // The place-name sheet (ProposePlaceNameScreen) is a SubCircuit screen.
            api(libs.circuitx.subcircuit)
            // UiError's reason.
            api(libs.dataresult)
            // ContentState and PagedState, and the shown-state rules over them (ContentShown, PagedShown, Comments).
            api(libs.dataresult.uistate)
            api(libs.kotlinx.collections.immutable)
            api(libs.kotlinx.io.bytestring)

            implementation(libs.compose.runtime)
        }
    }
}
