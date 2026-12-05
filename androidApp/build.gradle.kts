@file:Suppress("UnstableApiUsage")

import com.android.build.api.variant.HostTestBuilder
import com.ncorti.ktfmt.gradle.tasks.KtfmtCheckTask
import com.ncorti.ktfmt.gradle.tasks.KtfmtFormatTask

plugins {
    id("activitytracker.android.application")
    alias(libs.plugins.kotlin.compose)
    id("activitytracker.native.oauth")
}

android {
    namespace = "io.github.solcott.activitytracker.android"

    defaultConfig {
        applicationId = "io.github.solcott.activitytracker"
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures { compose = true }

    // Reference screenshots of every screen and shared component, from :app-fixtures' samples in AppPreview (dev/screenshot-tests).
    testOptions {
        // The preview renderer needs the app's compiled resources (themes, strings).
        unitTests.isIncludeAndroidResources = true
        screenshotTests.create("screenshotTest") {
            engineVersion = libs.versions.screenshot.get()
            targetVariants.add("debug")
            // Layoutlib renders the same sources identically on one machine; this only absorbs anti-aliasing noise.
            imageDifferenceThreshold = 0.0001f
            dependencies {
                implementation(projects.appCommonUi)
                implementation(projects.appFixtures)
                implementation(projects.featureClubUi)
                implementation(projects.featureCommentsUi)
                implementation(projects.featureDetailUi)
                implementation(projects.featureDivesiteUi)
                implementation(projects.featureEditUi)
                implementation(projects.featureFeedUi)
                implementation(projects.featureFeedfilterUi)
                implementation(projects.featureGearUi)
                implementation(projects.featureInboxUi)
                implementation(projects.featureInvitesUi)
                implementation(projects.featureLoginUi)
                implementation(projects.featureMapUi)
                implementation(projects.featureMediaUi)
                implementation(projects.featureModerationUi)
                implementation(projects.featurePostUi)
                implementation(projects.featureProfileUi)
                implementation(projects.featureRecordUi)
                implementation(projects.featureReportUi)
                implementation(projects.featureSearchUi)
                implementation(projects.featureSegmentUi)
                implementation(projects.featureSensorsUi)
                implementation(projects.featureSettingsUi)
                implementation(projects.featureTrimUi)
                implementation(projects.featureUploadsUi)
                implementation(projects.uiDesignsystem)
                implementation(libs.compose.material3)
                implementation(libs.compose.ui.tooling)
                implementation(libs.screenshot.validation.api)
            }
        }
    }
}

androidComponents {
    // AGP registers Compose Preview tasks for every variant, not only the suite's, and they fail to configure without unit tests.
    beforeVariants(selector().withBuildType("release")) { variant -> variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = true }
    onVariants { variant ->
        // Derived from activitytracker.appviewPublicUrl, like NetworkConfigs.NATIVE_REDIRECT_SCHEME and the AppView's.
        variant.manifestPlaceholders.put("oauthRedirectScheme", nativeOAuth.redirectScheme)
        // The https links' host (ui/deep-links); a build without one claims a host no URL has, leaving the app's own scheme.
        val linkHost = nativeOAuth.linkHost.map { it.ifEmpty { "links.invalid" } }
        variant.manifestPlaceholders.put("linkHost", linkHost)
        // Unit tests merge the app manifest too, now that they include Android resources (for the screenshot suite).
        variant.hostTests.values.forEach {
            it.manifestPlaceholders.put("oauthRedirectScheme", nativeOAuth.redirectScheme)
            it.manifestPlaceholders.put("linkHost", linkHost)
        }
    }
}

dependencies {
    implementation(projects.composeApp)
    implementation(projects.coreData)
    implementation(projects.coreLocation)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.work.runtime)
    // Composables and the state writes behind each recomposition in system traces (scripts/compose-trace.sh). Debug only: its
    // receiver is exported without a permission, and it brings tracing-wire, Wire and okio.
    debugImplementation(libs.compose.runtime.tracing)
    testImplementation(kotlin("test"))
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
}

// Layoutlib renders a test JVM's screenshots in that JVM, which outgrows Test's default 512m heap. Forks split the suite's classes and
// share one 4g budget, so the forks' heaps together never exceed it, and several worktrees' checks don't swap. Four 1g forks run the
// suite fastest in it: most of a test's time is the engine's per-pixel diff and PNG writing, one core each. A fork's heap grows about
// 2 MB a test, which the engine keeps until the fork ends: at 300 tests a fork, a full GC left 672M of 1g, so the budget allows at most
// 4 forks (-PscreenshotTest.forks=2 gives each 2g; more than 4 still get 1g each, beyond the budget). Past about 1,700 references a
// fork's share outgrew 1g (Java heap space), so each fork restarts after 15 test classes (forkEvery counts classes: about 20 screenshots
// each, so about the 300 tests measured to fit): a few more start-ups, but the heap no longer grows with the suite.
val screenshotTestClassesPerFork = 15L
val screenshotTestForks = providers.gradleProperty("screenshotTest.forks").map(String::toInt).orElse(4)
val screenshotTestHeapMb = screenshotTestForks.map { forks -> maxOf(1024, 4096 / forks) }

tasks
    .withType<Test>()
    .matching { "ScreenshotTest" in it.name }
    .configureEach {
        maxHeapSize = "${screenshotTestHeapMb.get()}m"
        maxParallelForks = screenshotTestForks.get()
        forkEvery = screenshotTestClassesPerFork
    }

// The release variant has unit tests only so AGP can configure its Compose Preview tasks (beforeVariants above). They are the
// debug variant's tests over the same sources, so check runs them once. Its compilation still runs: that part is cheap.
tasks.named { it == "testReleaseUnitTest" }.configureEach { enabled = false }

// Robolectric reaches into FileDescriptor (and the JDK's SharedSecrets for it), which JDK 17+ closes.
tasks
    .withType<Test>()
    .matching { "UnitTest" in it.name }
    .configureEach { jvmArgs("--add-opens=java.base/java.io=ALL-UNNAMED", "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED") }

// AGP doesn't add the suite to check.
tasks.named("check") { dependsOn("testDebugScreenshotTestDefaultTestSuite") }

// The ktfmt plugin formats AGP's classic source sets, not a test suite's.
val screenshotTestSources = fileTree("src/screenshotTest/kotlin")
val ktfmtCheckScreenshotTest = tasks.register<KtfmtCheckTask>("ktfmtCheckScreenshotTest") { source = screenshotTestSources }

tasks.register<KtfmtFormatTask>("ktfmtFormatScreenshotTest") { source = screenshotTestSources }

tasks.named("ktfmtCheck") { dependsOn(ktfmtCheckScreenshotTest) }

tasks.named("check") { dependsOn(ktfmtCheckScreenshotTest) }
