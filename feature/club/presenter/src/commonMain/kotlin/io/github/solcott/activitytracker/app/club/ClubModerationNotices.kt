package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.lexicon.atgrp.ModEvent
import io.github.solcott.activitytracker.lexicon.atgrp.ModEventView
import io.github.solcott.activitytracker.lexicon.atgrp.ModStatus

/** How the author's own moderation history reads on their notice (clubs/club-moderation). */
internal object ClubModerationNotices {
    /**
     * Where the author's appeal stands, from their own history ([events], oldest first): none sent after the latest label, waiting, or
     * answered with the label kept.
     */
    fun appealState(events: List<ModEventView>): AppealState {
        val lastLabel = events.indexOfLast { it.event is ModEvent.Label && (it.event as ModEvent.Label).deleted != true }
        val lastAppeal = events.indexOfLast { it.event is ModEvent.Appeal }
        if (lastAppeal < 0 || lastAppeal < lastLabel) return AppealState.None
        val answered = events.drop(lastAppeal + 1).any { (it.event as? ModEvent.Status)?.status == ModStatus.RESOLVED }
        return if (answered) AppealState.Upheld else AppealState.Waiting
    }

    /** The last appeal among [events] (oldest first), with its note trimmed, or null when there's none. */
    fun lastAppeal(events: List<ModEventView>): ReviewAppeal? =
        events
            .lastOrNull { it.event is ModEvent.Appeal }
            ?.let { view ->
                ReviewAppeal(view.createdAt, (view.event as ModEvent.Appeal).note?.trim()?.ifEmpty { null })
            }
}
