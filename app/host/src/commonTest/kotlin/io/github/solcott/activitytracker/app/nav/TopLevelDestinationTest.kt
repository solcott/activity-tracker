package io.github.solcott.activitytracker.app.nav

import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.explore.ExploreScreen
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.segment.SegmentMapScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.TrailPhotosScreen
import io.github.solcott.activitytracker.app.segment.TrailReportsScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.inbox.InboxCounts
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
        assertEquals(TopLevelDestination.Explore, TopLevelDestination.of(ExploreScreen, viewer))
    }

    @Test
    fun eachTabIsNamedOnceForBothShells() {
        assertEquals(
            listOf(AppText.named("nav_feed"), AppText.named("nav_explore"), AppText.named("nav_clubs"), AppText.named("nav_you")),
            TopLevelDestination.entries.map { it.title },
        )
    }

    /** ui/app-shell: You alone says what the Inbox holds, and only while it holds something. */
    @Test
    fun youIsReadWithWhatTheInboxHolds() {
        val holding = InboxCounts(followRequests = 1, new = 3)
        val you = TopLevelDestination.You
        assertEquals(AppText.named("nav_inbox_count", you.title, AppText.written("4")), you.spoken(holding))
        assertEquals(
            AppText.named("nav_inbox_count", you.title, AppText.named("inbox_more_than", AppText.whole(100))),
            you.spoken(InboxCounts(new = 100, moreNew = true)),
        )
        assertEquals(you.title, you.spoken(InboxCounts(anyListed = true)))
        (TopLevelDestination.entries - you).forEach { assertEquals(it.title, it.spoken(holding)) }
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
