package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.TrailPhotoView
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.ContentState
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
    segments: SegmentRepository,
    clock: Clock,
): TrailPhotosState {
    val segment = screen.segment?.let(::AtUri)
    val path = screen.path?.let(::AtUri)
    val zone = remember { TimeZones.device() }
    val page =
        rememberRetainedPaging(screen, idOf = { photo: TrailPhotoView -> "${photo.report.value}#${photo.position}" }) { cursor ->
            flow { emit(reports.photosPaged(segment, path, cursor)) }
        }
    val changes by reports.changes.collectAsState()
    val photos = remember(page.state, changes) { page.state.origin?.let { reports.applyTo(page.state.items) } }
    // Opened from a section, its official photo leads, read from the path's view. The photos wait until that read answers, so the one
    // shown first never moves when it lands; a failed read lets them show without it.
    val sectionLead by
        produceRetainedState(SectionLead(resolved = screen.section == null || path == null), screen) {
            val name = screen.section ?: return@produceRetainedState
            val uri = path ?: return@produceRetainedState
            segments.pathOutcome(uri).collect { outcome ->
                when (outcome) {
                    is Outcome.Data -> value = SectionLead(true, outcome.data.sections.firstOrNull { it.name == name }?.photo)
                    is Outcome.Error -> if (!value.resolved) value = SectionLead(true, null)
                    else -> Unit
                }
            }
        }
    // A trail's official photo leads the riders' (segments/path-media), after a section's when one was opened: they shift the riders'
    // indexes by one each.
    val leads = listOfNotNull(sectionLead.photo, page.state.meta).mapIndexed { at, photo -> officialPage(photo, at) }
    val lead = leads.size
    // The screen counts riders' photos only, so the official ones the trail's lead with are added here, where they're known.
    val start = if (screen.official) 0 else screen.start.coerceAtLeast(0) + lead
    val viewer = rememberReportPhotos(page, photos.orEmpty().size + lead, start, moderation, blocks)
    val first = ContentState(photos, page.state.origin, page.state.refresh)
    val self = reports.self.value

    /** The rider's photo shown; null while the official photo shows. */
    fun shownPhoto(): TrailPhotoView? = photos?.getOrNull(viewer.index - lead)

    /** The photo shown, when it's someone else's. */
    fun others(): OthersPhoto? =
        shownPhoto()
            ?.takeIf { it.author.did.value != self }
            ?.let { OthersPhoto(ReportTarget.TrailReport(it.report, it.cid, it.author.did), it.position, it.author.shownName) }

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
                        avatar = photo.author.avatar,
                        avatarBlur = ModerationDecision.mediaOf(null, photo.author.labels),
                    )
                }
                riders?.takeIf { sectionLead.resolved && !viewer.reading }?.let { rows -> leads + rows }?.toImmutableList()
            },
        index = viewer.index,
        total = photos?.size?.plus(lead)?.takeIf { page.state.endReached },
        reporting = viewer.reporting,
        error = viewer.error,
    ) { event ->
        when (event) {
            TrailPhotosEvent.Back -> navigator.pop()
            TrailPhotosEvent.Retry -> page.retry()
            is TrailPhotosEvent.Show -> viewer.show(event.index)
            TrailPhotosEvent.OpenReport ->
                shownPhoto()?.let { navigator.goTo(TrailReportsScreen(it.segment.value, report = it.report.value)) }
            TrailPhotosEvent.OpenSegment -> shownPhoto()?.let { navigator.goTo(SegmentScreen(it.segment.value)) }
            TrailPhotosEvent.Report -> others()?.let(viewer::report)
            TrailPhotosEvent.Block -> others()?.let(viewer::block)
            TrailPhotosEvent.Remove -> {
                val photo = shownPhoto()?.takeIf { it.author.did.value == self } ?: return@TrailPhotosState
                viewer.flights.launchAction("remove", UiError.Kind.DeleteTrailReport, viewer.onError) { reports.removePhoto(photo) }
            }
            TrailPhotosEvent.DismissError -> viewer.dismissError()
        }
    }
}

/**
 * A trail's or section's official photo as one of the viewer's first pages (segments/path-media), the [at]th of them, which keys it apart
 * from the other: credited where a rider's names its author.
 */
private fun officialPage(photo: OfficialPhotoView, at: Int): TrailPhotoPage {
    val credit = PathMediaTexts.officialPhotoCredit(photo)
    return TrailPhotoPage(
        url = photo.image.fullsize,
        alt = photo.image.alt,
        blur = null,
        author = photo.attribution,
        age = credit.text,
        tags = null,
        report = "",
        position = at,
        segment = "",
        own = false,
        official = true,
        credit = credit,
    )
}

/** Whether the section the viewer was opened from has been read ([resolved]), and its official [photo] if it has one. */
private data class SectionLead(val resolved: Boolean, val photo: OfficialPhotoView? = null)
