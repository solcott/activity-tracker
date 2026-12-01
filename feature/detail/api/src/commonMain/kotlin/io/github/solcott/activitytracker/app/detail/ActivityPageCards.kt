package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * One row of the activity page's cards: an [open] card or a table alone, or strips side by side, "More charts" over them when [heading].
 * [key] is its first card's ([PageJump.card]).
 */
@Immutable class CardRow(val key: String, val cards: ImmutableList<MetricCard>, val open: Boolean, val heading: Boolean)

/** How the activity page lays out its cards, which both UIs follow (feed/activity-page-layout). */
object ActivityPageCards {
    /**
     * [content]'s cards in the sport's order, as rows: a card [isOpen] says shows open (or a table) takes a row of its own, and strips go
     * [columns] to a row, "More charts" over the first row of them when an open card comes before it. [isOpen] is the page's
     * [ActivityDetailPage.isOpen], or what a view shows open ahead of the state.
     */
    fun rows(content: ActivityPageContent, columns: Int, isOpen: (MetricCard) -> Boolean): ImmutableList<CardRow> {
        val rows = mutableListOf<CardRow>()
        val pending = mutableListOf<MetricCard>()
        var sawOpen = false
        var headed = false
        fun flush() {
            if (pending.isEmpty()) return
            val heading = sawOpen && !headed
            headed = headed || heading
            rows += CardRow(PageJump.card(pending.first().section), pending.toImmutableList(), open = false, heading = heading)
            pending.clear()
        }
        for (card in content.cards) {
            if (isOpen(card)) {
                flush()
                sawOpen = true
                rows += CardRow(PageJump.card(card.section), persistentListOf(card), open = true, heading = false)
            } else {
                pending += card
                if (pending.size >= columns) flush()
            }
        }
        flush()
        return rows.toImmutableList()
    }
}
