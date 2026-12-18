package io.github.solcott.activitytracker.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes androidApp's Baseline Profile: cold start into the feed, the feed's scroll and an activity's page, so ART compiles that code ahead
 * of time instead of interpreting it on first run. `./gradlew :androidApp:generateReleaseBaselineProfile` with the local stack up and an
 * emulator or device connected (API 33+, or rooted) saves it to androidApp/src/release/generated/baselineProfiles.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test
    fun generate() =
        // Not a startup profile, which orders the dex for start-up alone: this one goes on past it, through the feed and an activity.
        rule.collect(packageName = PACKAGE_NAME) {
            startToFeed()
            scrollFeed()
            openActivity()
        }
}
