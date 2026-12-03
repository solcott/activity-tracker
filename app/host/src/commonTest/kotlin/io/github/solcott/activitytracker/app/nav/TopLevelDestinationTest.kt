package io.github.solcott.activitytracker.app.nav

import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.segment.SegmentMapScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.TrailPhotosScreen
import io.github.solcott.activitytracker.app.segment.TrailReportsScreen
import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TopLevelDestinationTest {
    private val viewer = "did:plc:viewer"

    @Test
    fun eachTabIsFoundFromItsRoot() {
        TopLevelDestination.entries.forEach { assertEquals(it, TopLevelDestination.of(it.screen(viewer), viewer)) }
        assertEquals(TopLevelDestination.Feed, TopLevelDestination.of(FeedScreen, viewer))
        assertEquals(TopLevelDestination.Search, TopLevelDestination.of(AthleteSearchScreen, viewer))
    }

    @Test
    fun eachTabIsNamedOnceForBothShells() {
        assertEquals(
            listOf(AppText.named("nav_feed"), AppText.named("nav_search"), AppText.named("nav_clubs"), AppText.named("nav_you")),
            TopLevelDestination.entries.map { it.title },
        )
    }

    @Test
    fun onlyTheViewersOwnProfileIsTheYouTab() {
        assertEquals(TopLevelDestination.You, TopLevelDestination.of(ProfileScreen(viewer), viewer))
        assertNull(TopLevelDestination.of(ProfileScreen("did:plc:someone"), viewer))
    }

    @Test
    fun otherScreensAreNoTabsRoot() {
        assertNull(TopLevelDestination.of(ActivityDetailScreen("at://did:plc:a/app.activitytracker.activity/1"), viewer))
    }

    @Test
    fun navigationHidesOnlyOverFullScreenFlows() {
        assertTrue(TopLevelDestination.showsNavigation(FeedScreen))
        assertTrue(TopLevelDestination.showsNavigation(ProfileScreen("did:plc:someone")))
        assertTrue(TopLevelDestination.showsNavigation(ActivityDetailScreen("at://did:plc:a/app.activitytracker.activity/1")))
        assertFalse(TopLevelDestination.showsNavigation(RecordScreen))
        assertFalse(TopLevelDestination.showsNavigation(ManualActivityScreen))
        assertFalse(TopLevelDestination.showsNavigation(EditProfileScreen))
        assertTrue(TopLevelDestination.showsNavigation(SegmentScreen("at://did:plc:a/app.activitytracker.feed.segment/1")))
        assertFalse(TopLevelDestination.showsNavigation(SegmentMapScreen("at://did:plc:a/app.activitytracker.feed.segment/1")))
        // Trail photos full screen (segments/trail-reports), like the activity's gallery.
        assertFalse(TopLevelDestination.showsNavigation(TrailPhotosScreen(segment = "at://did:plc:a/app.activitytracker.feed.segment/1")))
        assertTrue(
            TopLevelDestination.showsNavigation(TrailReportsScreen("at://did:plc:a/app.activitytracker.feed.segment/1", "Wiggly Woods")),
        )
    }
}
