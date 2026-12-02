package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.calendar.RangePick
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.uistate.PagedState
import kotlinx.datetime.LocalDate

/**
 * The activities of one batch import (feed/import-cards), opened from its card on the timeline: [actor]'s (a DID) activities saved with
 * `importBatch` [batch] that the viewer may see, newest started first. [name] is the athlete as the card showed them, for the title; when
 * null (opened by link, ui/deep-links) the presenter loads the athlete's shown name.
 */
@CircuitSerializable(SessionScope::class)
data class ImportBatchScreen(val actor: String, val batch: String, val name: String? = null) : Screen

@Immutable
data class ImportBatchState(
    val name: String,
    /** The batch's activities loaded so far, and how loading them stands (ui/content-loading). */
    val activities: PagedState<ActivityView, Unit>,
    /** The signed-in athlete, so the UI can leave likes off their own activities. */
    val viewerDid: String,
    /** Labeled photos the viewer revealed on this screen. */
    val revealed: Revealed = Revealed(),
    /** An action that failed (a like); load failures are [activities]'. */
    val error: UiError? = null,
    /** The range tapped on the month grid, which narrows the list; none lists the whole batch (feed/import-cards). */
    val pick: RangePick = RangePick.None,
    /** The month the grid shows; null for the newest loaded. */
    val month: LocalDate? = null,
    val eventSink: (ImportBatchEvent) -> Unit,
) : CircuitUiState {
    /** The loaded activities the range shows, newest started first; a copy Swift can read. */
    val shown: List<ActivityView>
        get() = ImportBatchTexts.inRange(activities.items, pick.range).toList()
}

sealed interface ImportBatchEvent {
    data object Back : ImportBatchEvent

    /** Loads the next page; ignored while a page is loading, after a failed page, or when there are no more. */
    data object LoadMore : ImportBatchEvent

    /** Loads again what failed to load, and only that: the first page, or the page that failed. */
    data object Retry : ImportBatchEvent

    /** A tap on one of [ImportBatchState.activities]. */
    data class Activity(val event: ActivityListEvent) : ImportBatchEvent

    /** A day tapped on the month grid: the first of a range, or its other end. */
    data class DayTapped(val day: LocalDate) : ImportBatchEvent

    /** The range chip's clear, or Show all. */
    data object RangeCleared : ImportBatchEvent

    /** The grid stepped to [month]'s first day. */
    data class MonthShown(val month: LocalDate) : ImportBatchEvent
}
