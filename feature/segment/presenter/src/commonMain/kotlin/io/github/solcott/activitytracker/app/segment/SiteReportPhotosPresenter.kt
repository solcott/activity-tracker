package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.site.SiteReportTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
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
    val page =
        rememberRetainedPaging(screen, idOf = { report: SiteReportView -> report.uri }) { cursor ->
            flow { emit(reports.reportsPaged(site, cursor)) }
        }
    val state = page.state
    // The viewer's deletes show at once, as in the list See report opens.
    val changes by reports.changes.collectAsState()
    val photos =
        remember(state, changes) {
            val deleted = changes[site.value]?.deleted.orEmpty()
            state.items.filterNot { it.uri.value in deleted }.flatMap { report -> report.images.indices.map { SitePhoto(report, it) } }
        }
    val viewer = rememberReportPhotos(page, photos.size, screen.start, moderation, blocks)

    /** The photo shown, when it's someone else's. */
    fun others(): OthersPhoto? =
        photos
            .getOrNull(viewer.index)
            ?.takeIf { it.report.author.did != self }
            ?.let { (report, at) ->
                OthersPhoto(ReportTarget.TrailReport(report.uri, report.cid, report.author.did), at + 1, report.author.shownName)
            }

    val now = clock.now()
    return TrailPhotosState(
        content =
            if (viewer.reading || state.origin == null)
                ContentState(null, status = state.refresh.takeIf { it is LoadStatus.Failed } ?: LoadStatus.Loading)
            else ContentState(photos.map { it.page(now, zone, self.value, system) }.toImmutableList(), state.origin, state.refresh),
        index = viewer.index,
        total = photos.size.takeIf { state.endReached },
        reporting = viewer.reporting,
        error = viewer.error,
    ) { event ->
        when (event) {
            TrailPhotosEvent.Back -> navigator.pop()
            TrailPhotosEvent.Retry -> page.retry()
            is TrailPhotosEvent.Show -> viewer.show(event.index)
            TrailPhotosEvent.OpenReport ->
                photos.getOrNull(viewer.index)?.let { navigator.goTo(SiteReportsScreen(screen.site, report = it.report.uri.value)) }
            TrailPhotosEvent.Report -> others()?.let(viewer::report)
            TrailPhotosEvent.Block -> others()?.let(viewer::block)
            TrailPhotosEvent.DismissError -> viewer.dismissError()
            // A site's photo has no segment, and leaves only with its report.
            TrailPhotosEvent.OpenSegment,
            TrailPhotosEvent.Remove -> Unit
        }
    }
}

/** Photo [at] (from 0) of [report]. */
private data class SitePhoto(val report: SiteReportView, val at: Int) {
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
            avatarBlur = ModerationDecision.mediaOf(null, report.author.labels),
            ofSite = true,
        )
    }
}
