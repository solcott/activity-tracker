package io.github.solcott.activitytracker.data.activity

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

/**
 * A change the athlete's PDS refused (data/outbox): its rejected write and the writes held behind it, which share its [holdKey] (an
 * activity's is its [rkey]). [kind] says what it is, and [label] what it's called when its record doesn't say ("Visibility of Morning
 * ride"); an activity's [title], [sport] and [startedAt] come from its queued record, when there is one.
 */
@Immutable
data class RejectedChange(
    val rkey: String,
    val kind: Kind,
    val rejectedAt: Instant,
    val title: String? = null,
    val sport: String? = null,
    val startedAt: Instant? = null,
    val holdKey: String = rkey,
    val label: String? = null,
    /**
     * Whether the PDS refused it for a permission the session wasn't granted (auth/permission-sets): signing in again sends it, so the
     * queue offers that in place of Retry and Discard.
     */
    val needsSignIn: Boolean = false,
    /**
     * Whether the app refused it before sending, its record not matching its lexicon (data/record-validation): no server saw it, so the
     * queue says it couldn't publish it rather than that the server refused it.
     */
    val invalidRecord: Boolean = false,
) {
    enum class Kind {
        Activity,
        Like,
        Repost,
        Comment,
        CommentHide,
        Block,
        Mute,
        Segment,
        SegmentStar,
        /** A change of who sees an activity, named by its [RejectedChange.label], the activity's title. */
        Visibility,
        /** A save of the athlete's profile, its hidden details or units. */
        Profile,
        /** A follow or unfollow. */
        Follow,
        /** An answer to a follow request, or a follower removed. */
        FollowRequest,
        /** A gear item, collection or default. */
        Gear,
        /** A goal: added, changed, skipped, paused, resumed, ended or deleted, named by its label. */
        Goal,
        /** An invitation to an activity, or its answer. */
        Invite,
        /** A settings change, named by its page ([RejectedChange.label], a [SettingsPage] name). */
        Settings,
        Other,
    }

    /** The settings pages a refused [Kind.Settings] change is named by ([label]). */
    enum class SettingsPage {
        ActivityDefaults,
        SegmentsAndGroups,
        Clubs,
        TrainingZones,
    }

    /** The settings page this change is from, when it's a [Kind.Settings] change. */
    val settingsPage: SettingsPage?
        get() = if (kind == Kind.Settings) SettingsPage.entries.firstOrNull { it.name == label } else null
}
