plugins { id("activitytracker.kmp.library") }

// The app's links (ui/deep-links): the path of every screen a link can open, the stack a link builds, and the URL forms that are links.
// Pure Kotlin over the screens' contracts, so it parses before any graph or session exists (Android's intent, the web's start-up URL)
// and in plain JVM tests. It sees features only through their API modules (dev/module-boundaries) and isn't exported to Swift: Swift
// hands a link over as text through IosApp.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreLexicon)
            api(libs.circuit.runtime)

            implementation(projects.appCommonApi)
            // Every feature's contracts but the two with no screen a link opens: the feed filter bar and the report sheet are sub-screens.
            featureModules(FeatureModuleKind.API, except = setOf("feedfilter", "report")).forEach { implementation(project(it)) }
            implementation(libs.ktor.http)
        }
    }
}
