package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.TrailReportView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import io.github.solcott.uistate.pageOf
import io.github.solcott.uistate.updated
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.TimeZone

/**
 * Every report on a segment (segments/trail-reports), newest first and paged: the last 14 days, then older ones. The viewer deletes their
 * own; anyone else's they report or block. Their deletes and removed photos show at once over the pages already read. Opened at a report,
 * it reads pages until that one is listed ([ReportOpening]).
 */
@CircuitInject(TrailReportsScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList") // The reads and writes of the list, and the segment's name for a page opened by link.
fun TrailReportsPresenter(
    screen: TrailReportsScreen,
    navigator: Navigator,
    reports: TrailReports,
    segments: SegmentRepository,
    moderation: ReportRepository,
    blocks: BlockRepository,
    clock: Clock,
): TrailReportsState {
    val segment = AtUri(screen.segment)
    val zone = remember { TimeZones.device() }
    val self = reports.self.value
    val page =
        rememberRetainedPaging(screen, idOf = TrailReportRow::uri) { cursor ->
            flow {
                emit(
                    reports.reportsPaged(segment, cursor).mapData { read ->
                        val now = clock.now()
                        pageOf(read.items.map { rowOf(it, now, zone, self) }, read.next)
                    },
                )
            }
        }
    // The viewer's deletes and removed photos show at once.
    val changes by reports.changes.collectAsState()
    val shown =
        remember(page.state, changes) {
            val change = changes[segment.value] ?: return@remember page.state
            page.state.updated(TrailReportRow::uri) { rows ->
                rows
                    .filterNot { it.uri in change.deleted }
                    .map { row -> row.copy(photos = row.photos.filterNot { it.url in change.removedPhotos }.toImmutableList()) }
            }
        }

    return rememberReportList(
        ReportList(
            paging = page,
            shown = shown,
            name = rememberShownName(screen.name, segment) { segments.segment(segment).currentName },
            report = screen.report,
            photosAt = { TrailPhotosScreen(segment = screen.segment, start = it) },
            delete = { reports.delete(it, segment) },
        ),
        navigator,
        moderation,
        blocks,
    )
}

/** [report] as a row at [now] in [zone], marked when it's [self]'s own. */
private fun rowOf(report: TrailReportView, now: Instant, zone: TimeZone, self: String) =
    TrailReportRow(
        uri = report.uri.value,
        cid = report.cid.value,
        author = report.author.shownName,
        authorDid = report.author.did.value,
        avatar = report.club.let { club -> if (club != null) club.avatar else report.author.avatar },
        age = TrailReportTexts.age(report.indexedAt, now, zone),
        tags = report.conditions.map(TrailReportTexts::tag).toImmutableList(),
        note = report.note?.let { MentionText.of(it, report.noteFacets) },
        photos = report.images.map { PhotoThumb(it.fullsize, it.alt, TrailReportTexts.blurOf(report)) }.toImmutableList(),
        current = TrailReportTexts.isCurrent(report, now),
        own = report.author.did.value == self,
        club = report.club?.displayName,
        clubDid = report.club?.did?.value,
        avatarBlur = ModerationDecision.mediaOf(null, report.author.labels).takeIf { report.club == null },
    )
