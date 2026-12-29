// Exported to Swift in debug builds, for the native views' previews and snapshot tests (dev/ios-snapshot-tests). The samples are States the
// UIs take as params, so the contract convention holds them to the contracts' stability.
plugins { id("activitytracker.module.api") }

// Sample states and builders for UI tests, presenter tests, previews and screenshot tests. Contracts and lexicon only: no Room, Ktor or UI.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreLexicon)
            // Every feature's contracts, whose screens the samples are states of.
            featureModules(FeatureModuleKind.API).forEach { api(project(it)) }
        }
    }
}
