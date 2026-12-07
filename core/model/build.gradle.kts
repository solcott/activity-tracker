plugins { id("activitytracker.kmp.library") }

// Pure client models (dev/module-boundaries): units, sports, training zones, chart axes, layout and text helpers. No Room, Metro or
// network: :core-data, which holds those, depends on this module, never the other way.
kotlin {
    sourceSets {
        commonMain.dependencies {
            // Lexicon types in signatures (Sport, ActivityType, TrainingDetails), and DeviceThresholds in ThresholdUpdates'.
            api(projects.coreActivityfile)
            api(projects.coreLexicon)

            // @Immutable on the chart and unit models states carry. Annotation-only.
            implementation(libs.compose.runtime.annotation)
            // Unicode normalization (data/text/Diacritics.kt), the same on every target.
            implementation(libs.normalize)
        }
    }
}
