package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.of
import kotlinx.serialization.Serializable

/*
 * Club events (clubs/club-events): the community calendar's events a club writes into its events space, a `calendar.collection` space
 * ([Nsid.SPACE_CLUB_EVENTS]), with our own details beside them, and members' RSVPs. The schema types are generated from
 * `lexicons/app/activitytracker/club/` (dev/lexicon-mirror); what's here is what they can't hold.
 */

/** [kind] as a reader treats it: unknown reads as [ClubEventKind.WORKOUT]. */
fun ClubEventKind.of(kind: String?): String = kind?.takeIf { it in all } ?: WORKOUT

/** The smallest cap an event may set; null means no cap. */
val ClubEventDetailsRecord.Companion.MIN_CAP: Int
    get() = 1

/** Whether the event was cancelled. */
val ClubEventView.cancelled: Boolean
    get() = CalendarEventStatus.of(status) == CalendarEventStatus.CANCELLED

/** Shown as Time changed. */
val ClubEventView.rescheduled: Boolean
    get() = CalendarEventStatus.of(status) == CalendarEventStatus.RESCHEDULED

/** Going has reached the cap. */
val ClubEventView.full: Boolean
    get() = cap?.let { goingCount >= it } ?: false

/** The event's own key. */
val ClubEventView.rkey: String
    get() = uri.rkey.orEmpty()

/** `app.activitytracker.feed.defs#activityClubEvent`: the club event an activity is linked to. */
@Immutable @Serializable data class ActivityClubEvent(val uri: AtUri, val name: String, val club: Did, val clubName: String)
