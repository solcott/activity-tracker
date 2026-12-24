package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mentions.mentionString
import io.github.solcott.activitytracker.app.report.BlockConfirmDialog
import io.github.solcott.activitytracker.app.report.ReportTexts
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.lazyCardRow
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.detail_more
import io.github.solcott.activitytracker.composeApp.resources.trail_conditions_none
import io.github.solcott.activitytracker.composeApp.resources.trail_report_delete
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Every report on a segment (segments/trail-reports), or on a crag or water spot (sites/crags): "Last 14 days · 5 reports", then "Older ·
 * 3" muted, each over one card of report strips (the author's avatar, name and age, its tags and photo count) that open in place one at a
 * time to the tags, note and photos, the newest open at first; each with a menu offering Report and Block on someone else's and Delete on
 * the viewer's own.
 */
@CircuitInject(TrailReportsScreen::class, SessionScope::class)
@Composable
fun TrailReportsUi(state: TrailReportsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(TrailReportsEvent.Retry) }
    val listState = rememberLazyListState()
    val landOn = state.landOn
    SideEffect(landOn) {
        val index = state.reports.items.indexOfFirst { it.uri == landOn }
        if (index >= 0) {
            listState.requestScrollToItem(index)
            state.eventSink(TrailReportsEvent.Landed)
        }
    }
    ListScreen(
        title = state.name,
        onBack = { state.eventSink(TrailReportsEvent.Back) },
        modifier = modifier,
        listState = listState,
        canLoadMore = state.reports.canLoadMore,
        onLoadMore = { state.eventSink(TrailReportsEvent.LoadMore) },
        edgeToEdge = true,
    ) {
        pagedRefreshStatus(state.reports, UiError.Kind.LoadTrailReports, retry)
        errorItem(state.error)
        itemsIndexed(state.reports.items, key = { _, row -> row.uri }) { index, row ->
            val heading = state.heading(index)
            Column {
                heading?.let { text -> AppSectionHeader(text.string(), Modifier.padding(top = if (index == 0) 0.dp else 16.dp)) }
                Box(Modifier.lazyCardRow(first = heading != null, last = state.endsSection(index))) { ReportStrip(row, state) }
            }
        }
        pagedFooter(state.reports, UiError.Kind.LoadTrailReports, retry) { EmptyListText(stringResource(Res.string.trail_conditions_none)) }
    }
    ReportingHost(state.reporting)
}

/**
 * One report as a strip: the avatar, "Maya Chen · 2 days ago" over its tags and photo count; open, its tags, note and photos, then its
 * menu.
 */
@Composable
private fun ReportStrip(row: TrailReportRow, state: TrailReportsState) {
    AppSummaryStrip(
        title = row.title.string(),
        summary = row.summary?.string(),
        isOpen = state.isOpen(row),
        onToggle = { state.eventSink(TrailReportsEvent.ToggleReport(row.uri)) },
        rowModifier = Modifier.testTag(TrailReportsTags.strip(row.uri)),
        leading = {
            // A club's report goes under the club's rounded square, as a club is drawn everywhere.
            val club = row.club
            val clubDid = row.clubDid
            if (club != null && clubDid != null) ClubAvatar(clubDid, club, row.avatar, AVATAR_SIZE)
            else Avatar(row.avatar, LabelText.name(row.author).string(), AVATAR_SIZE)
        },
        muted = !row.current,
    ) {
        if (row.tags.isNotEmpty()) {
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    gap(8.dp)
                },
            ) {
                row.tags.forEach { ConditionChip(it, closed = TrailReportTexts.isClosed(it)) }
            }
        }
        row.note?.let {
            Text(
                mentionString(it) { target -> state.eventSink(TrailReportsEvent.OpenMention(target)) },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (row.photos.isNotEmpty()) ReportPhotos(row.photos) { state.eventSink(TrailReportsEvent.OpenPhoto(row.uri, it + 1)) }
        // The report's menu ends its opened body, so the closed line keeps only its chevron (DESIGN.md "Strips").
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { RowMenu(row, state) }
    }
}

/** A report's photos in a row of small squares. */
@Composable
private fun ReportPhotos(photos: ImmutableList<PhotoThumb>, onOpen: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        photos.forEachIndexed { index, photo -> PhotoThumbTile(photo, onOpen = { onOpen(index) }, Modifier.size(ROW_PHOTO)) }
    }
}

/** The "…" menu: Delete on the viewer's own report, Report (when a labeler is set up) and Block on anyone else's. */
@Composable
private fun RowMenu(row: TrailReportRow, state: TrailReportsState) {
    var confirmingBlock by remember { mutableStateOf(false) }
    val send = state.eventSink
    val delete = stringResource(Res.string.trail_report_delete)
    val report = ReportTexts.menuEntry.string()
    val block = ReportTexts.block.string()
    val items =
        remember(row.uri, row.own, state.reporting.available, delete, report, block) {
            buildList {
                if (row.own) {
                    add(AppMenuItem(delete, AppIcon.Delete, destructive = true) { send(TrailReportsEvent.Delete(row.uri)) })
                } else {
                    if (state.reporting.available) add(AppMenuItem(report) { send(TrailReportsEvent.Report(row.uri)) })
                    add(AppMenuItem(block, destructive = true) { confirmingBlock = true })
                }
            }
                .toImmutableList()
        }
    AppMoreMenu(stringResource(Res.string.detail_more), items)
    if (confirmingBlock) {
        BlockConfirmDialog(
            row.blockTitle,
            onBlock = {
                confirmingBlock = false
                send(TrailReportsEvent.Block(row.uri))
            },
            onDismiss = { confirmingBlock = false },
        )
    }
}

/** Where tests find a report's strip. */
internal object TrailReportsTags {
    fun strip(uri: String): String = "trail-report-$uri"
}

private val AVATAR_SIZE = 40.dp
private val ROW_PHOTO = 72.dp
