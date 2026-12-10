package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable

/**
 * Carries the reading position between the one column and the paned page when the window crosses 840dp (feed/activity-page-layout), by the
 * item at the top: each layout notes its lists here as it composes, and the layout that replaces it starts its own lists where the leaving
 * one's top item is. The column's overview (the mosaic) is the pane's media; an item the other layout lacks (the medium column has no panel
 * of its own) gives way to the next one it has.
 */
@Stable
internal class PageScrollCarry {
    private var column: Placed? = null
    private var pane: Placed? = null
    private var cards: Placed? = null

    /** Notes the column's list, its items keyed by [keys] in order. */
    fun column(list: LazyListState, keys: List<String>) {
        column = Placed(list, keys)
    }

    /** Notes the paned page's two lists. */
    fun paned(paneList: LazyListState, paneKeys: List<String>, cardsList: LazyListState, cardsKeys: List<String>) {
        pane = Placed(paneList, paneKeys)
        cards = Placed(cardsList, cardsKeys)
    }

    /** The side pane's list, started where the column was when its top item belongs in the pane. */
    fun intoPane(paneKeys: List<String>, cardsKeys: List<String>): LazyListState =
        column?.takeUnless { it.topKey in cardsKeys }?.startIn(paneKeys) ?: LazyListState()

    /** The cards' list, started where the column was when its top item is a card, the segments or the lifts. */
    fun intoCards(cardsKeys: List<String>): LazyListState = column?.takeIf { it.topKey in cardsKeys }?.startIn(cardsKeys) ?: LazyListState()

    /** The column's list, started where the cards were, or the pane while the cards are at their top. */
    fun intoColumn(columnKeys: List<String>): LazyListState {
        val from = cards?.takeIf { it.scrolled } ?: pane ?: return LazyListState()
        return from.startIn(columnKeys) ?: LazyListState()
    }

    private class Placed(val list: LazyListState, val keys: List<String>) {
        val scrolled: Boolean
            get() = list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0

        val topKey: String?
            get() = keys.getOrNull(list.firstVisibleItemIndex)

        /** A list over [to] starting at this one's top item, or the next it has; null at the top or when it has none of them. */
        fun startIn(to: List<String>): LazyListState? {
            val first = list.firstVisibleItemIndex
            val i = (first until keys.size).firstOrNull { sameItem(keys[it], to) in to }?.takeIf { scrolled } ?: return null
            return LazyListState(to.indexOf(sameItem(keys[i], to)), if (i == first) list.firstVisibleItemScrollOffset else 0)
        }

        /** [key] as [to] names it: the column's overview is the pane's media, and the pane's refresh row sits over it. */
        private fun sameItem(key: String, to: List<String>): String =
            when {
                key == PageJump.OVERVIEW && MEDIA_KEY in to -> MEDIA_KEY
                (key == MEDIA_KEY || key == REFRESH_KEY) && PageJump.OVERVIEW in to -> PageJump.OVERVIEW
                else -> key
            }
    }
}

internal const val MEDIA_KEY = "media"
internal const val REFRESH_KEY = "refresh"

/** The side pane's items in order, while All data isn't open in it. */
internal fun paneKeys(state: ActivityDetailPage, offersData: Boolean): List<String> = buildList {
    add(REFRESH_KEY)
    add(MEDIA_KEY)
    add(PANEL_KEY)
    if (ActivityPageTexts.showsManageLines(state)) add(MANAGE_KEY)
    add("social")
    if (state.showsGroup) add(PageJump.GROUP)
    add("trainingLoad")
    if (offersData) add(PageJump.ALL_DATA)
}

/** The cards pane's items in order: the cards' item always, then the segments and lifts. */
internal fun cardsKeys(state: ActivityDetailPage): List<String> = buildList {
    add(CARDS_KEY)
    if (state.segments.isNotEmpty()) add(PageJump.SEGMENTS)
    if (state.lifts.isNotEmpty()) add("lifts")
}
