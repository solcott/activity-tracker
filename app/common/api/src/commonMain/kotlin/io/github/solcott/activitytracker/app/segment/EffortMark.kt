package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText

/** How an [EffortMark] is drawn (DESIGN.md "Small badges", Record). */
enum class EffortMarkKind {
    /** The solid badge with a trophy: the one mark that leads its list. */
    Solid,
    /** The quiet neutral badge with a trophy: a past PR on a segment's own page. */
    Quiet,
    /** Muted words with no fill: a first time, 2nd or 3rd best, the time gained. */
    Muted,
    /** A leaderboard place, in ink. */
    Place,
    /** A top 3 leaderboard place, in ink after an amber medal. */
    Podium,
}

/**
 * One thing an effort's row says of it under its name (segments/segment-efforts): its [text] ("PR"), drawn as [kind] says, and what a
 * screen reader says in its place ([spoken], "Personal record"). A class so Swift can read a list of them.
 */
@Immutable data class EffortMark(val kind: EffortMarkKind, val text: AppText, val spoken: AppText = text)
