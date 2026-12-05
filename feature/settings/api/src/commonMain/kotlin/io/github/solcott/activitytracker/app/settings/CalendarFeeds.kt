package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText

/**
 * Settings → Clubs' Calendar feed (clubs/club-events "Calendar feed settings"): a club's private feed URL, opened from its strip and
 * fetched then, to copy or reset. Its own sink, so the page that places it handles nothing of it.
 */
@Immutable
data class CalendarFeedFields(
    /** The club whose feed shows, by DID; null with none open. */
    val open: String? = null,
    /** The open club's feed URL, once fetched. */
    val url: String? = null,
    /** Whether the URL is being fetched or reset. */
    val loading: Boolean = false,
    /** Whether Reset is asking first, saying old subscriptions stop. */
    val confirmingReset: Boolean = false,
    /** Why fetching or resetting the URL failed. */
    val error: UiError? = null,
    val eventSink: (CalendarFeedEvent) -> Unit = {},
) {
    /** Whether [club]'s feed is the one open. */
    fun isOpen(club: String): Boolean = open == club

    /** Whether Copy and Reset are offered: the URL fetched and nothing running. */
    val canAct: Boolean
        get() = url != null && !loading
}

sealed interface CalendarFeedEvent {
    /** Opens [club]'s feed, fetching its URL; again closes it. */
    data class Toggle(val club: String) : CalendarFeedEvent

    /** Asks before resetting the open club's URL. */
    data object AskReset : CalendarFeedEvent

    /** Answers [AskReset]: [yes] replaces the URL, so the old one stops answering. */
    data class ConfirmReset(val yes: Boolean) : CalendarFeedEvent

    /** Fetches the open club's URL again after a failure. */
    data object Retry : CalendarFeedEvent
}

/** What Calendar feed says. */
object CalendarFeedTexts {
    val title: AppText = AppText.named("club_calendar_feed")
    val copy: AppText = AppText.named("club_calendar_feed_copy")
    val reset: AppText = AppText.named("club_calendar_feed_reset")
    val resetTitle: AppText = AppText.named("club_calendar_feed_reset_title")
    val resetBody: AppText = AppText.named("club_calendar_feed_reset_body")
    val copied: AppText = AppText.named("club_calendar_feed_copied")
}
