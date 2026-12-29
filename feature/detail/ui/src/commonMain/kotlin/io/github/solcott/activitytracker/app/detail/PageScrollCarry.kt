package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import io.github.solcott.activitytracker.app.ui.PanesScroll

/**
 * Carries the reading position between the one column and the paned page when the window crosses 840dp (feed/activity-page-layout), by the
 * item at the top: each layout notes its scrolls here as it composes, and the layout that replaces it starts its own where the leaving
 * one's top item is. The column's header is an item of its list, and the paned page's stands over its two.
 */
@Stable
internal class PageScrollCarry {
    private var column: Placed? = null
    private var side: Placed? = null
    private var cards: Placed? = null
    private var page: PanesScroll? = null

    /** Notes the column's list, its items keyed by [keys] in order. */
    fun column(list: LazyListState, keys: List<String>) {
        column = Placed(list, keys)
    }

    /** Notes the paned page's two lists, and the [page] they and the header scroll in. */
    fun paned(sideList: LazyListState, sideKeys: List<String>, cardsList: LazyListState, cardsKeys: List<String>, page: PanesScroll) {
        side = Placed(sideList, sideKeys)
        cards = Placed(cardsList, cardsKeys)
        this.page = page
    }

    /** Whether the column had scrolled past its header, so the paned page starts under its own. */
    val pastHeader: Boolean
        get() = column?.let { it.list.firstVisibleItemIndex > 0 } ?: false

    /** The trailing column's list, started where the one column was when its top item belongs there. */
    fun intoSide(sideKeys: List<String>, cardsKeys: List<String>): LazyListState =
        column?.takeUnless { it.topKey in cardsKeys }?.startIn(sideKeys) ?: LazyListState()

    /** The cards' list, started where the column was when its top item is a card, the segments or the lifts. */
    fun intoCards(cardsKeys: List<String>): LazyListState = column?.takeIf { it.topKey in cardsKeys }?.startIn(cardsKeys) ?: LazyListState()

    /** The column's list, started where the cards were, or the trailing column while the cards are at their top, or the header. */
    fun intoColumn(columnKeys: List<String>): LazyListState {
        val page = page ?: return LazyListState()
        val from = cards?.takeIf { it.scrolled } ?: side
        return if (page.pastHead) from?.startIn(columnKeys) ?: LazyListState() else LazyListState(0, page.state.value)
    }

    private class Placed(val list: LazyListState, val keys: List<String>) {
        val scrolled: Boolean
            get() = list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0

        val topKey: String?
            get() = keys.getOrNull(list.firstVisibleItemIndex)

        /** A list over [to] starting at this one's top item, or the next it has; null when it has none of them. */
        fun startIn(to: List<String>): LazyListState? {
            val first = list.firstVisibleItemIndex
            val i = (first until keys.size).firstOrNull { keys[it] in to } ?: return null
            return LazyListState(to.indexOf(keys[i]), if (i == first) list.firstVisibleItemScrollOffset else 0)
        }
    }
}

/** The trailing column's items in order, while All data isn't open in it. */
internal fun sideKeys(state: ActivityDetailPage, offersData: Boolean): List<String> = buildList {
    addAll(afterPanelKeys(state))
    if (offersData) add(PageJump.ALL_DATA)
}

/** The cards pane's items in order: the cards' item always, then the segments, the places' cards, lifts and tracks. */
internal fun cardsKeys(state: ActivityDetailPage): List<String> = buildList {
    add(CARDS_KEY)
    if (state.segments.isNotEmpty()) add(PageJump.SEGMENTS)
    addAll(sitesReachedKeys(state))
    if (state.lifts.isNotEmpty()) add(LIFTS_KEY)
    if (state.tracks.isNotEmpty()) add(TRACKS_KEY)
}
