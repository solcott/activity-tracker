package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.site.SiteReportTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.segments.SiteReports
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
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

/** Every report on a crag or water spot (sites/crags, sites/water-spots), listed as [TrailReportsPresenter] lists a segment's. */
@CircuitInject(SiteReportsScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList") // The reads and writes of the list, the site's name for a page opened by link, and the water's units.
fun SiteReportsPresenter(
    screen: SiteReportsScreen,
    navigator: Navigator,
    reports: SiteReports,
    sites: SiteRepository,
    units: UnitsRepository,
    moderation: ReportRepository,
    blocks: BlockRepository,
    clock: Clock,
): TrailReportsState {
    val site = AtUri(screen.site)
    val zone = remember { TimeZones.device() }
    val self = reports.self.value
    val system by units.units.collectAsState()
    val page =
        rememberRetainedPaging(listOf(screen, system), idOf = TrailReportRow::uri) { cursor ->
            flow {
                emit(
                    reports.reportsPaged(site, cursor).mapData { read ->
                        val now = clock.now()
                        pageOf(read.items.map { rowOf(it, now, zone, self, system) }, read.next)
                    },
                )
            }
        }
    // The viewer's deletes show at once.
    val changes by reports.changes.collectAsState()
    val shown =
        remember(page.state, changes) {
            val deleted = changes[site.value]?.deleted.orEmpty()
            if (deleted.isEmpty()) page.state else page.state.updated(TrailReportRow::uri) { rows -> rows.filterNot { it.uri in deleted } }
        }
    return rememberReportList(
        ReportList(
            paging = page,
            shown = shown,
            name = rememberShownName(screen.name, site) { sites.site(site).currentName },
            report = screen.report,
            photosAt = { SiteReportPhotosScreen(screen.site, start = it) },
            delete = { report ->
                val photos = page.state.items.firstOrNull { it.uri == report.value }?.photos.orEmpty()
                reports.delete(report, site, photos.map { it.url })
            },
        ),
        navigator,
        moderation,
        blocks,
    )
}

/** [report] as a row at [now] in [zone], its water in [units], marked when it's [self]'s own. */
private fun rowOf(report: SiteReportView, now: Instant, zone: TimeZone, self: String, units: UnitSystem) =
    TrailReportRow(
        uri = report.uri.value,
        cid = report.cid.value,
        author = report.author.shownName,
        authorDid = report.author.did.value,
        avatar = report.author.avatar,
        age = TrailReportTexts.age(report.indexedAt, now, zone),
        tags = SiteReportTexts.tags(report, units).toImmutableList(),
        note = report.note?.let { MentionText.of(it, report.noteFacets) },
        photos = report.images.map { PhotoThumb(it.fullsize, it.alt, SiteReportTexts.blurOf(report)) }.toImmutableList(),
        current = TrailReportTexts.isCurrent(report.current, report.indexedAt, now),
        own = report.author.did.value == self,
        avatarBlur = ModerationDecision.mediaOf(null, report.author.labels),
    )
