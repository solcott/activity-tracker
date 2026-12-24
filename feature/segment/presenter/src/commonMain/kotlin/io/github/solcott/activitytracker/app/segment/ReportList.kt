package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.mentionScreen
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.circuit.Paging
import io.github.solcott.uistate.pagedStateOf

/**
 * One place's reports for [rememberReportList]: the pages read ([paging]) and what of them shows with this session's changes ([shown]), the
 * place's [name], the [report] it's opened at, the viewer over its photos from the nth ([photosAt]), and how the viewer's own is deleted.
 */
internal class ReportList(
    val paging: Paging<TrailReportRow, Unit>,
    val shown: PagedState<TrailReportRow, Unit>,
    val name: String,
    val report: String?,
    val photosAt: (start: Int) -> Screen,
    val delete: suspend (AtUri) -> Unit,
)

/**
 * The page of a segment's, crag's or spot's reports from its [list]: which is open, landing on the one it was opened at ([ReportOpening]),
 * and the menu's Delete, Report and Block.
 */
@Composable
internal fun rememberReportList(
    list: ReportList,
    navigator: Navigator,
    moderation: ReportRepository,
    blocks: BlockRepository,
): TrailReportsState {
    val shown = list.shown
    val flights = rememberSingleFlight()
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val onError: (UiError) -> Unit = { error = it }

    // Retained but not saved: the newest open until the viewer picks, then theirs, kept across a return from the photo viewer.
    var picked by rememberRetained { mutableStateOf(false) }
    var chosen by rememberRetained { mutableStateOf<String?>(null) }
    val opening = rememberRetained(list.report) { ReportOpening(list.report) }
    // After the paging's own effects, which make what they load answer, as `rememberComments` does.
    @Suppress("UnnecessaryLaunchedEffect") LaunchedEffect(opening, shown) { opening.readOn(shown, list.paging::loadMore) }
    val listed = if (opening.reading) pagedStateOf() else shown
    val openReport = if (picked) chosen else (listed.items.firstOrNull { it.uri == list.report } ?: listed.items.firstOrNull())?.uri

    val reporting = rememberReporting(moderation) { author, _ -> flights.blockReported(author, blocks) { error = it } }

    /** The row at [uri] shown in the list, if [own] says whose it is. */
    fun find(uri: String, own: Boolean) = shown.items.firstOrNull { it.uri == uri }?.takeIf { it.own == own }

    return TrailReportsState(
        name = list.name,
        reports = listed,
        reporting = reporting,
        error = error,
        openReport = openReport,
        landOn = opening.landOn,
    ) { event ->
        when (event) {
            TrailReportsEvent.Back -> navigator.pop()
            TrailReportsEvent.Retry -> list.paging.retry()
            TrailReportsEvent.LoadMore -> list.paging.loadMore()
            is TrailReportsEvent.Delete ->
                find(event.uri, own = true)?.let { row ->
                    flights.launchAction(row.uri, UiError.Kind.DeleteTrailReport, onError) { list.delete(AtUri(row.uri)) }
                }
            is TrailReportsEvent.Report ->
                find(event.uri, own = false)?.let { row ->
                    reporting.eventSink(
                        ReportingEvent.Open(ReportTarget.TrailReport(AtUri(row.uri), Cid(row.cid), Did(row.authorDid)), row.author),
                    )
                }
            is TrailReportsEvent.Block ->
                find(event.uri, own = false)?.let { row ->
                    flights.launchAction("block", UiError.Kind.UpdateBlock, onError) { blocks.setBlocked(Did(row.authorDid), true) }
                }
            is TrailReportsEvent.OpenPhoto -> {
                val before = shown.items.takeWhile { it.uri != event.uri }.sumOf { it.photos.size }
                navigator.goTo(list.photosAt(before + event.position - 1))
            }
            TrailReportsEvent.DismissError -> error = null
            TrailReportsEvent.Landed -> opening.landed()
            is TrailReportsEvent.OpenMention -> mentionScreen(event.target)?.let(navigator::goTo)
            is TrailReportsEvent.ToggleReport -> {
                chosen = event.uri.takeIf { it != openReport }
                picked = true
            }
        }
    }
}

/**
 * The list opened at [report]: its pages are read until it's listed, the page keeping its first load up so the list never shows somewhere
 * else first. A report that isn't there, or a page that fails on the way, leaves the list as it opens without one.
 */
@Stable
private class ReportOpening(private val report: String?) {
    private var found by mutableStateOf(false)

    var reading by mutableStateOf(report != null)
        private set

    /** The report to scroll to, once it's listed and until [landed], so coming back doesn't again. */
    val landOn: String?
        get() = report.takeIf { found }

    fun landed() {
        found = false
    }

    /** Takes the next step towards the report with the rows [shown] now. */
    fun readOn(shown: PagedState<TrailReportRow, Unit>, loadMore: () -> Unit) {
        if (!reading) return
        when {
            shown.items.any { it.uri == report } -> {
                found = true
                reading = false
            }
            shown.refresh is LoadStatus.Failed || shown.append is LoadStatus.Failed || shown.endReached -> reading = false
            shown.canLoadMore -> loadMore()
        }
    }
}
