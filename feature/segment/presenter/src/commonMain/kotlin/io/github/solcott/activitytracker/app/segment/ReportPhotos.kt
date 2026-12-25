package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.circuit.Paging

/** A photo of someone else's report, for Report and Block: photo [position] (from 1) of [report], by the author shown as [author]. */
internal class OthersPhoto(val report: ReportTarget.TrailReport, val position: Int, val author: String)

/**
 * What the full-screen viewers of a trail's and of a site's report photos share: the photo shown ([index], from 0), whether the one it was
 * opened at is still being read ([reading]), a failed action or page ([error]), and Report and Block.
 */
@Suppress("LongParameterList") // What both viewers read and do, made only by rememberReportPhotos.
internal class ReportPhotos(
    val index: Int,
    val reading: Boolean,
    val reporting: Reporting,
    val error: UiError?,
    val flights: SingleFlight,
    val onError: (UiError?) -> Unit,
    private val blocks: BlockRepository,
    val show: (Int) -> Unit,
    val dismissError: () -> Unit,
) {
    fun report(photo: OthersPhoto) {
        reporting.eventSink(ReportingEvent.Open(ReportTarget.TrailPhoto(photo.report, photo.position), photo.author))
    }

    fun block(photo: OthersPhoto) {
        flights.launchAction("block", UiError.Kind.UpdateBlock, onError) { blocks.setBlocked(photo.report.author, true) }
    }
}

/**
 * [ReportPhotos] over the [count] photos read so far by [paging], opened at the one at [start] until the viewer swipes. More are read until
 * that one is there, and then as a swipe comes near the last.
 */
@Composable
internal fun rememberReportPhotos(
    paging: Paging<*, *>,
    count: Int,
    start: Int,
    moderation: ReportRepository,
    blocks: BlockRepository,
): ReportPhotos {
    val state = paging.state
    val flights = rememberSingleFlight()
    // The page the viewer swiped to; null until they do, while [start] shows, which may still move as what leads the photos is read.
    var swiped by rememberRetained { mutableStateOf<Int?>(null) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // The failed page load the viewer dismissed, which then stops showing until another fails.
    var dismissedPageFailure by rememberRetained { mutableStateOf<LoadStatus?>(null) }
    val asked = (swiped ?: start).coerceAtLeast(0)
    // After the paging's own effects, which make what they load answer, as `rememberComments` does.
    @Suppress("UnnecessaryLaunchedEffect")
    LaunchedEffect(state, asked, count) {
        if (state.canLoadMore && state.append !is LoadStatus.Failed && asked >= count - PREFETCH) paging.loadMore()
    }
    val pageFailure = (state.append as? LoadStatus.Failed)?.takeIf { it != dismissedPageFailure }
    return ReportPhotos(
        index = asked.coerceIn(0, (count - 1).coerceAtLeast(0)),
        // Nothing shows until the photo opened is read, so another never shows in its place.
        reading = swiped == null && asked >= count && !state.endReached && state.append !is LoadStatus.Failed,
        reporting = rememberReporting(moderation) { author, _ -> flights.blockReported(author, blocks) { error = it } },
        // A page that failed to load shows like a failed action, over the photos already read; the next swipe tries it again.
        error = error ?: pageFailure?.let { UiError(UiError.Kind.LoadTrailReports, it.error) },
        flights = flights,
        onError = { error = it },
        blocks = blocks,
        show = { index ->
            swiped = index.coerceAtLeast(0)
            if (state.append is LoadStatus.Failed) paging.retry()
        },
        dismissError = {
            if (error == null) dismissedPageFailure = pageFailure
            error = null
        },
    )
}

/** How close to the last photo read a swipe loads the next page. */
private const val PREFETCH = 3
