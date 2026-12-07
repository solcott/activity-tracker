package io.github.solcott.activitytracker.data.clubs

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic

/** What a club's moderator answers a report with (clubs/club-moderation). */
enum class ReviewAnswer {
    /** Resolve with no label. */
    KEEP,

    /** `!hide`: collapsed behind a warning inside the club. */
    HIDE,

    /** `!takedown`: served to no one in the club but its author. */
    TAKE_DOWN,

    /** Delete the author's membership. */
    REMOVE,

    /** Keep the author's membership as `banned` alone, and label their account `banned` in the members space. */
    BAN,

    /** On a subject its author's appeal reopened: delete the club's `!takedown` and `!hide` labels on it. */
    REVERSE,
}

/** A club the athlete moderates with open reports, for the Inbox and Manage club's banner; [view] is the club's row, when it's known. */
@Immutable data class ClubReportsWaiting(val club: Did, val open: Int, val view: ClubViewBasic? = null)
