package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.TrailPhotoView
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flow

/**
 * Trail photos full screen (segments/trail-reports): one segment's, or a trail's, paged as the viewer swipes. The viewer removes their own
 * from the trail; anyone else's they report or block.
 */
@CircuitInject(TrailPhotosScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The reads and writes of the viewer, an event per action.
fun TrailPhotosPresenter(
    screen: TrailPhotosScreen,
    navigator: Navigator,
    reports: TrailReports,
    moderation: ReportRepository,
    blocks: BlockRepository,
    clock: Clock,
): TrailPhotosState {
    val segment = screen.segment?.let(::AtUri)
    val path = screen.path?.let(::AtUri)
    val zone = remember { TimeZones.device() }
    val flights = rememberSingleFlight()
    var index by rememberRetained { mutableIntStateOf(screen.start.coerceAtLeast(0)) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // The failed page load the viewer dismissed, which then stops showing until another fails.
    var dismissedPageFailure by rememberRetained { mutableStateOf<LoadStatus?>(null) }
    val page =
        rememberRetainedPaging(screen, idOf = { photo: TrailPhotoView -> "${photo.report.value}#${photo.position}" }) { cursor ->
            flow { emit(reports.photosPaged(segment, path, cursor)) }
        }
    val pageFailure = (page.state.append as? LoadStatus.Failed)?.takeIf { it != dismissedPageFailure }
    val changes by reports.changes.collectAsState()
    val photos = remember(page.state, changes) { page.state.origin?.let { reports.applyTo(page.state.items) } }
    // A trail's official photo leads the riders' (segments/path-media): it shifts their indexes by one.
    val official = page.state.meta
    val lead = if (official != null) 1 else 0
    val first = ContentState(photos, page.state.origin, page.state.refresh)
    val self = reports.self.value

    /** The rider's photo shown; null while the official photo shows. */
    fun shownPhoto(): TrailPhotoView? = photos?.getOrNull(index - lead)

    /** The next page, or the one that failed again. */
    fun loadMore() = if (page.state.append is LoadStatus.Failed) page.retry() else page.loadMore()

    val reporting = rememberReporting(moderation) { author, _ -> flights.blockReported(author, blocks) { error = it } }

    val now = clock.now()
    return TrailPhotosState(
        content =
            first.mapContent {
                val riders = photos?.map { photo ->
                    TrailPhotoPage(
                        url = photo.image.fullsize,
                        alt = photo.image.alt,
                        blur = TrailReportTexts.thumb(photo).blur,
                        author = photo.author.shownName,
                        age = TrailReportTexts.age(photo.indexedAt, now, zone),
                        tags = TrailReportTexts.tags(photo.conditions),
                        report = photo.report.value,
                        position = photo.position,
                        segment = photo.segment.value,
                        own = photo.author.did.value == self,
                    )
                }
                riders?.let { rows -> listOfNotNull(official?.let(::officialPage)) + rows }?.toImmutableList()
            },
        index = index.coerceIn(0, ((photos?.size ?: 1) + lead - 1).coerceAtLeast(0)),
        total = photos?.size?.plus(lead)?.takeIf { page.state.endReached },
        reporting = reporting,
        // A page that failed to load shows like a failed action, over the photos already read; the next swipe tries it again.
        error = error ?: pageFailure?.let { UiError(UiError.Kind.LoadTrailReports, it.error) },
    ) { event ->
        when (event) {
            TrailPhotosEvent.Back -> navigator.pop()
            TrailPhotosEvent.Retry -> page.retry()
            is TrailPhotosEvent.Show -> {
                index = event.index.coerceAtLeast(0)
                if (event.index >= (photos?.size ?: 0) + lead - PREFETCH) loadMore()
            }
            TrailPhotosEvent.OpenReport -> {
                val photo = shownPhoto() ?: return@TrailPhotosState
                navigator.goTo(TrailReportsScreen(photo.segment.value))
            }
            TrailPhotosEvent.OpenSegment -> shownPhoto()?.let { navigator.goTo(SegmentScreen(it.segment.value)) }
            TrailPhotosEvent.Report -> {
                val photo = shownPhoto()?.takeIf { it.author.did.value != self } ?: return@TrailPhotosState
                val report = ReportTarget.TrailReport(photo.report, photo.cid, photo.author.did)
                reporting.eventSink(
                    ReportingEvent.Open(ReportTarget.TrailPhoto(report, photo.position), photo.author.shownName),
                )
            }
            TrailPhotosEvent.Block -> {
                val photo = shownPhoto()?.takeIf { it.author.did.value != self } ?: return@TrailPhotosState
                flights.launchAction("block", UiError.Kind.UpdateBlock, { error = it }) { blocks.setBlocked(photo.author.did, true) }
            }
            TrailPhotosEvent.Remove -> {
                val photo = shownPhoto()?.takeIf { it.author.did.value == self } ?: return@TrailPhotosState
                flights.launchAction("remove", UiError.Kind.DeleteTrailReport, { error = it }) { reports.removePhoto(photo) }
            }
            TrailPhotosEvent.DismissError -> {
                if (error == null) dismissedPageFailure = pageFailure
                error = null
            }
        }
    }
}

/** A trail's official photo as the viewer's first page (segments/path-media): credited where a rider's names its author. */
private fun officialPage(photo: OfficialPhotoView): TrailPhotoPage {
    val credit = PathMediaTexts.officialPhotoCredit(photo)
    return TrailPhotoPage(
        url = photo.image.fullsize,
        alt = photo.image.alt,
        blur = null,
        author = photo.attribution,
        age = credit.line,
        tags = null,
        report = "",
        position = 0,
        segment = "",
        own = false,
        official = true,
        credit = credit,
    )
}

/** How close to the last photo read a swipe loads the next page. */
private const val PREFETCH = 3
