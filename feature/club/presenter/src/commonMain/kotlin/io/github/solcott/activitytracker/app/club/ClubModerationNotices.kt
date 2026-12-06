package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.lexicon.atgrp.ModEvent
import io.github.solcott.activitytracker.lexicon.atgrp.ModEventView
import io.github.solcott.activitytracker.lexicon.atgrp.ModStatus
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import kotlin.time.Instant

/** How the author's own moderation history reads on their notice (clubs/club-moderation). */
internal object ClubModerationNotices {
    /**
     * Where the author's appeal stands, from their own history ([events], oldest first): none sent after the latest label, waiting,
     * reversed (the club's label deleted after it, none left live), or answered with the label kept.
     */
    fun appealState(events: List<ModEventView>): AppealState {
        val lastLabel = events.indexOfLast { it.event is ModEvent.Label && (it.event as ModEvent.Label).deleted != true }
        val lastAppeal = events.indexOfLast { it.event is ModEvent.Appeal }
        if (lastAppeal < 0 || lastAppeal < lastLabel) return AppealState.None
        val after = events.drop(lastAppeal + 1)
        return when {
            deletedLabelAfter(events, lastAppeal) != null && ClubModerationRepository.liveActionLabels(null, events).isEmpty() ->
                AppealState.Reversed
            after.any { (it.event as? ModEvent.Status)?.status == ModStatus.RESOLVED } -> AppealState.Upheld
            else -> AppealState.Waiting
        }
    }

    /** The last appeal among [events] (oldest first), with its note trimmed, or null when there's none. */
    fun lastAppeal(events: List<ModEventView>): ReviewAppeal? =
        events
            .lastOrNull { it.event is ModEvent.Appeal }
            ?.let { view ->
                ReviewAppeal(view.createdAt, (view.event as ModEvent.Appeal).note?.trim()?.ifEmpty { null })
            }

    /**
     * The club's label taken back on the author's appeal, from their own history ([events], oldest first): the last label deleted after
     * their latest appeal, with when, while none is live; null otherwise.
     */
    fun reversal(events: List<ModEventView>): Reversal? =
        deletedLabelAfter(events, events.indexOfLast { it.event is ModEvent.Appeal })
            ?.takeIf { appealState(events) == AppealState.Reversed }
            ?.let { Reversal((it.event as ModEvent.Label).value, it.createdAt) }

    /**
     * The last deletion of a `!takedown` or `!hide` label in [events] after the one at [index]; other labels' deletions reverse nothing.
     */
    private fun deletedLabelAfter(events: List<ModEventView>, index: Int): ModEventView? =
        events.drop(index + 1).lastOrNull { view ->
            val label = view.event as? ModEvent.Label
            label?.deleted == true && (label.value == LabelValue.TAKEDOWN || label.value == LabelValue.HIDE)
        }

    /** A label ([value], `!takedown` or `!hide`) the club took back [at] a time. */
    data class Reversal(val value: String, val at: Instant)
}
