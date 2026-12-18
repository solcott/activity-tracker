plugins { id("activitytracker.kmp.compose") }

// The design system: the adaptive wrappers every screen builds from (ui/adaptive), the per-platform theme, charts and test tags. No app
// contracts and no feature code; :core-model for the charts' shared rules.
kotlin {
    sourceSets {
        commonMain.dependencies {
            // The charts take its ChartAxis and BandStop, the rules every UI's charts share.
            api(projects.coreModel)
            // AppTextField takes the app's TextFieldState, as the contracts do.
            api(projects.coreTextfield)
            api(projects.uiResources)
            api(libs.kotlinx.collections.immutable)
            api(libs.vico.multiplatform)

            implementation(libs.compose.material.icons.core)
            // The shell's Add menu closes on Back (ShellAddFab).
            implementation(libs.navigationevent.compose)
        }
        // ReportDrawnWhen's Android side.
        androidMain.dependencies { implementation(libs.androidx.activity.compose) }
    }
}

// The shared parts' behaviour (an explanation opening, a choice list's rows) renders in jvmTest.
composeUiTests { jvm = true }
