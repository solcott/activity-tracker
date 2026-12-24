package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.site.SiteReportTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.segments.SiteReports
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.TimeZone

/**
 * The photos of a crag's or spot's reports full screen (sites/crags), as [TrailPhotosPresenter] shows a segment's. They come with the
 * reports, whose pages are read until the one opened is there and as the viewer nears the last; one without photos is read past.
 */
@CircuitInject(SiteReportPhotosScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The reads and writes of the viewer, an event per action.
fun SiteReportPhotosPresenter(
    screen: SiteReportPhotosScreen,
    navigator: Navigator,
    reports: SiteReports,
    units: UnitsRepository,
    moderation: ReportRepository,
    blocks: BlockRepository,
    clock: Clock,
): TrailPhotosState {
    val site = AtUri(screen.site)
    val zone = remember { TimeZones.device() }
    val self = reports.self
    val system by units.units.collectAsState()
    val flights = rememberSingleFlight()
    var asked by rememberRetained { mutableStateOf(screen.start.coerceAtLeast(0)) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // The failed page load the viewer dismissed, which then stops showing until another fails.
    var dismissedPageFailure by rememberRetained { mutableStateOf<LoadStatus?>(null) }
    val page =
        rememberRetainedPaging(screen, idOf = { report: SiteReportView -> report.uri }) { cursor ->
            flow { emit(reports.reportsPaged(site, cursor)) }
        }
    val state = page.state
    val photos = remember(state) { state.items.flatMap { report -> report.images.indices.map { SitePhoto(report, it) } } }
    // Nothing shows until the photo opened is read, so another never shows in its place.
    val reading = asked >= photos.size && !state.endReached && state.append !is LoadStatus.Failed
    // After the paging's own effects, which make what they load answer, as `rememberComments` does.
    @Suppress("UnnecessaryLaunchedEffect")
    LaunchedEffect(state, asked) {
        if (state.canLoadMore && state.append !is LoadStatus.Failed && asked >= photos.size - PREFETCH) page.loadMore()
    }
    val index = asked.coerceIn(0, (photos.size - 1).coerceAtLeast(0))
    val pageFailure = (state.append as? LoadStatus.Failed)?.takeIf { it != dismissedPageFailure }
    val reporting = rememberReporting(moderation) { author, _ -> flights.blockReported(author, blocks) { error = it } }

    /** The photo shown, when it's someone else's. */
    fun others(): SitePhoto? = photos.getOrNull(index)?.takeIf { it.report.author.did != self }

    val now = clock.now()
    return TrailPhotosState(
        content =
            if (reading || state.origin == null)
                ContentState(null, status = state.refresh.takeIf { it is LoadStatus.Failed } ?: LoadStatus.Loading)
            else ContentState(photos.map { it.page(now, zone, self.value, system) }.toImmutableList(), state.origin, state.refresh),
        index = index,
        total = photos.size.takeIf { state.endReached },
        reporting = reporting,
        // A page that failed to load shows like a failed action, over the photos already read; the next swipe tries it again.
        error = error ?: pageFailure?.let { UiError(UiError.Kind.LoadTrailReports, it.error) },
    ) { event ->
        when (event) {
            TrailPhotosEvent.Back -> navigator.pop()
            TrailPhotosEvent.Retry -> page.retry()
            is TrailPhotosEvent.Show -> {
                asked = event.index.coerceAtLeast(0)
                if (state.append is LoadStatus.Failed) page.retry()
            }
            TrailPhotosEvent.OpenReport ->
                photos.getOrNull(index)?.let { navigator.goTo(SiteReportsScreen(screen.site, report = it.report.uri.value)) }
            TrailPhotosEvent.Report ->
                others()?.let { photo ->
                    val report = ReportTarget.TrailReport(photo.report.uri, photo.report.cid, photo.report.author.did)
                    reporting.eventSink(
                        ReportingEvent.Open(ReportTarget.TrailPhoto(report, photo.at + 1), photo.report.author.shownName),
                    )
                }
            TrailPhotosEvent.Block ->
                others()?.let { photo ->
                    flights.launchAction("block", UiError.Kind.UpdateBlock, { error = it }) {
                        blocks.setBlocked(photo.report.author.did, true)
                    }
                }
            TrailPhotosEvent.DismissError -> {
                if (error == null) dismissedPageFailure = pageFailure
                error = null
            }
            // A site's photo has no segment, and leaves only with its report.
            TrailPhotosEvent.OpenSegment,
            TrailPhotosEvent.Remove -> Unit
        }
    }
}

/** Photo [at] (from 0) of [report]. */
private class SitePhoto(val report: SiteReportView, val at: Int) {
    fun page(now: Instant, zone: TimeZone, self: String, units: UnitSystem): TrailPhotoPage {
        val image = report.images[at]
        return TrailPhotoPage(
            url = image.fullsize,
            alt = image.alt,
            blur = SiteReportTexts.blurOf(report),
            author = report.author.shownName,
            age = TrailReportTexts.age(report.indexedAt, now, zone),
            tags = AppText.joined(SiteReportTexts.tags(report, units)),
            report = report.uri.value,
            position = at + 1,
            segment = "",
            own = report.author.did.value == self,
            avatar = report.author.avatar,
            ofSite = true,
        )
    }
}

/** How close to the last photo read a swipe loads the next page. */
private const val PREFETCH = 3
