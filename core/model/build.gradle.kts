plugins {
    id("activitytracker.kmp.library")
    // SentClubInvite is kept as JSON by the data layer.
    alias(libs.plugins.kotlin.serialization)
}

// Pure client models (dev/module-boundaries): units, sports, training zones, chart axes, layout and text helpers, and the value types
// the screen contracts carry (SessionScope, upload, moderation, auth, club, profile, trim and export types). No Room, Metro or
// network: :core-data, which holds those, depends on this module, never the other way.
kotlin {
    sourceSets {
        commonMain.dependencies {
            // Lexicon types in signatures (Sport, ActivityType, TrainingDetails), and DeviceThresholds in ThresholdUpdates'.
            api(projects.coreActivityfile)
            api(projects.coreLexicon)
            // GeoPoint and the GPX MIME type, in the export and route types the screen contracts carry.
            api(projects.coreLocation)
            // DataError in AuthStatus.Failed: the pure Outcome types, no I/O.
            api(libs.dataresult)

            // @Immutable on the chart and unit models states carry. Annotation-only.
            implementation(libs.compose.runtime.annotation)
            // Unicode normalization (data/text/Diacritics.kt), the same on every target.
            implementation(libs.normalize)
        }
    }
}
