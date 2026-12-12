package io.github.solcott.activitytracker.app.nav

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When iOS's tab bar accessory shows (ui/app-shell). */
class ShellAccessoryTest {
    @Test
    fun theFeedShowsItsPill() {
        assertTrue(ShellAccessory.showsFeedPill(TopLevelDestination.Feed, recording = false))
        assertTrue(ShellAccessory.shows(TopLevelDestination.Feed, recording = false))
    }

    @Test
    fun clubsShowsNothingWhileNothingRecords() {
        assertFalse(ShellAccessory.showsFeedPill(TopLevelDestination.Clubs, recording = false))
        assertFalse(ShellAccessory.shows(TopLevelDestination.Clubs, recording = false))
    }

    @Test
    fun aRecordingShowsOnEveryTabInPlaceOfThePill() {
        TopLevelDestination.entries.forEach { tab ->
            assertTrue(ShellAccessory.shows(tab, recording = true))
            assertFalse(ShellAccessory.showsFeedPill(tab, recording = true))
        }
    }
}
