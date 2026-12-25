package io.github.solcott.activitytracker.app.nav

import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.app.edit.EditActivityScreen
import io.github.solcott.activitytracker.app.explore.ExploreScreen
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.map.RouteMapScreen
import io.github.solcott.activitytracker.app.media.MediaGalleryScreen
import io.github.solcott.activitytracker.app.onboarding.OnboardingScreen
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.segment.SegmentMapScreen
import io.github.solcott.activitytracker.app.segment.TrailPhotosScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.InboxCountTexts
import io.github.solcott.activitytracker.app.trim.TrimScreen
import io.github.solcott.activitytracker.data.inbox.InboxCounts

/**
 * The signed-in app's tabs (sidebar entries on wide desktop and web). Each keeps its own back stack. Both shells name them by [title]; each
 * gives them its own icon: the Compose shell in `:composeApp`, the iOS shell in Swift.
 */
enum class TopLevelDestination {
    Feed,
    Explore,
    Clubs,
    You;

    /** The tab's name in the bar, rail or sidebar. */
    val title: AppText
        get() =
            AppText.named(
                when (this) {
                    Feed -> "nav_feed"
                    Explore -> "nav_explore"
                    Clubs -> "nav_clubs"
                    You -> "nav_you"
                },
            )

    /** [title] as a screen reader says it: You with what the athlete's Inbox holds ("You, 4 in Inbox"), the rest by their names. */
    fun spoken(inbox: InboxCounts): AppText = if (this == You) withInbox(title, inbox) else title

    /** The root screen of this tab's back stack. */
    fun screen(viewerDid: String): Screen =
        when (this) {
            Feed -> FeedScreen
            Explore -> ExploreScreen
            Clubs -> ClubsHomeScreen
            You -> ProfileScreen(viewerDid)
        }

    companion object {
        /** [name], and how much the Inbox holds while it holds something: You, or the web's menu that You is in (ui/app-shell). */
        fun withInbox(name: AppText, inbox: InboxCounts): AppText =
            InboxCountTexts.text(inbox)?.let { AppText.named("nav_inbox_count", name, it) } ?: name

        /** The tab whose back stack has [root] at the bottom, or null when [root] isn't a tab's root. */
        fun of(root: Screen, viewerDid: String): TopLevelDestination? = entries.firstOrNull { it.screen(viewerDid) == root }

        /**
         * Whether the tab bar, rail or sidebar shows over [top], the screen on top of the stack. Not over a flow with its own finish
         * (recording, adding or importing an activity, editing the profile), which takes the whole window.
         */
        fun showsNavigation(top: Screen): Boolean =
            top !in FullScreenFlows &&
                top !is ImportActivityScreen &&
                top !is EditActivityScreen &&
                top !is TrimScreen &&
                top !is MediaGalleryScreen &&
                top !is RouteMapScreen &&
                top !is SegmentMapScreen &&
                top !is TrailPhotosScreen

        private val FullScreenFlows = setOf(RecordScreen, ManualActivityScreen, EditProfileScreen, OnboardingScreen)
    }
}
