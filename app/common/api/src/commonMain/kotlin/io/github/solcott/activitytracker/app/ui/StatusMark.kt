package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText

/**
 * Which state a status badge shows (DESIGN.md "Badges and audience"): each UI draws its own icon for it, and [StatusMark.alert] says which
 * take the error tint.
 */
enum class StatusKind {
    /** Waiting on someone else: a club request. A clock. */
    Pending,

    /** An event that won't happen. A cross. */
    Cancelled,

    /** An event whose time moved after people answered. A clock. */
    TimeChanged,

    /** An event at its cap. Two people. */
    Full,

    /** Gear put away. An archive box. */
    Retired,

    /** A trail its steward says is open. A check. */
    Open,

    /** Someone the club banned, on their join request. A no-entry sign. */
    Banned,

    /** A place waiting for enough athletes to use it. A clock. */
    Proposed,

    /** A place set aside as a copy of an earlier one. An archive box. */
    Duplicate,

    /** A place too few athletes used, set aside. An archive box. */
    Archived,

    /** A trail its steward says is closed. The closed symbol, in the error tint as the trail page's band. */
    Closed,

    /** A water spot an agency warns people off (an algae bloom, a water-quality notice). A warning triangle, in the neutral fill. */
    Advisory,

    /** A race open for racing now (clubs/race-events). A record mark, in the neutral fill. */
    Live,

    /**
     * Nothing asked for yet: a race's course grant before its organizer asks (segments/trail-updates). No icon, in the neutral fill, so it
     * doesn't read as a wait.
     */
    NotAsked,
}

/**
 * A state shown as a status badge (`StatusBadge` in both UIs): its [text] and its [kind], which picks the icon and the tint. A role or a
 * label ("Owner", "Follows you") is a plain `MarkBadge` instead, so a state never reads as one.
 */
@Immutable
data class StatusMark(val text: AppText, val kind: StatusKind) {
    /** Whether the badge takes the error tint: only for a closure (a closed trail), never for a state that merely needs noticing. */
    val alert: Boolean
        get() = kind == StatusKind.Closed

    /** Whether the badge is drawn as a plain neutral `MarkBadge`, with no icon: a state that waits on no one (Not asked). */
    val neutral: Boolean
        get() = kind == StatusKind.NotAsked

    companion object {
        /** A trail's status, a steward's or its land manager's: Closed in the error tint, or Open with the check. */
        fun trail(closed: Boolean): StatusMark =
            if (closed) StatusMark(AppText.named("steward_closed"), StatusKind.Closed)
            else StatusMark(AppText.named("steward_open"), StatusKind.Open)
    }
}
