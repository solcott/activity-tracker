package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.ActivityCardContent
import io.github.solcott.activitytracker.app.activitylist.CardRunRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.chart.LineChartUi
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.like_content_description
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GroupPartner
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

@Composable
fun ActivityCard(
    activity: ActivityView,
    onClick: () -> Unit,
    /** Null leaves the author unclickable, e.g. on their own profile. */
    onAuthorClick: (() -> Unit)?,
    /** Null hides the like button, e.g. on the viewer's own activities. A non-public activity never shows it, nor any counts. */
    onLike: (() -> Unit)?,
    /** Opens the activity's media full screen, at an index. */
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** The viewer's own activity: each detail category stored narrower than it shows a lock. */
    isOwn: Boolean = false,
    /** The viewer revealed its blurred photos on this screen. */
    revealed: Boolean = false,
    onReveal: () -> Unit = {},
) {
    val content = remember(activity, isOwn) { ActivityCardContent(activity, isOwn) }
    val record = content.record
    val units = LocalUnitSystem.current
    AppCard(onClick, modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // A blurred avatar is revealed on the athlete's profile, which a tap here opens.
            AuthorHeader(activity.author, onClick = onAuthorClick, beside = { VisibilityBadge(activity.visibilityOrPublic) }) {
                Text(
                    content.startLine(LocalClock.current.now(), LocalTimeZone.current).string(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                content.together()?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ModerationNotice(content.decision, isOwn, warn = content.warn)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Untitled cards already show the type as their title, so the icon only needs describing when there's a title.
                ActivityTypeIcon(content.type, contentDescription = content.typeDescription()?.string())
                Text(content.title().string(), style = MaterialTheme.typography.titleMedium)
            }
            content.diveSite()?.let { DiveSite(it) }
            content.descriptionText()?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            StatsRow(content.stats(units).stats())
            if (isOwn) CategoryLocks(remember(activity) { narrowerCategories(activity) })
            val gaps = remember(record) { record.polylineGaps?.toImmutableList() }
            MediaMosaicUi(
                content.mosaic,
                content.media,
                onOpen = { onOpenMedia(it) },
                height = CARD_MOSAIC_HEIGHT,
                map =
                    record.polyline?.let { polyline -> { mapModifier, mapHeight -> RouteMapTile(polyline, mapHeight, gaps, mapModifier) } },
                blur = content.blur,
                revealed = revealed,
                onReveal = onReveal,
                takenDown = content.takenDown,
            )
            CardPreviewBody(content)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onLike != null) {
                    LikeButton(content.liked, stringResource(Res.string.like_content_description), onLike)
                }
                Text(content.counts().string(), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** One labelled figure in a [StatsRow]. */
@Immutable data class Stat(val label: String, val value: String)

@Composable
fun StatsRow(stats: ImmutableList<Stat>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        stats.forEach { (label, value) ->
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall)
                Text(value, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** A dive's site, by name, with a location pin. */
@Composable
fun DiveSite(name: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        PlatformIcon(AppIcon.Location, contentDescription = null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Whom an activity was done with (feed/group-activities): "with Bob", "with Bob and Carol", or "with Bob and 2 others". */
@Composable fun togetherWith(partners: ImmutableList<GroupPartner>): String = ActivityCardContent.togetherWith(partners)?.string().orEmpty()

/**
 * What the card shows under its map and photos (feed/feed-cards, [ActivityCardContent.preview]): set apart from them by a hairline, its
 * title ("Splits", "Depth", "Runs") with its summary beside it, then the laps' splits or a dive's depth as a sparkline, or a ski day's
 * first runs; nothing when the card shows nothing there.
 */
@Composable
private fun CardPreviewBody(content: ActivityCardContent, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val title = content.previewTitle() ?: return
    val chart = remember(content, units) { content.previewChart(units) }
    val runs = remember(content, units) { content.runRows(units).toImmutableList() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (content.separatesPreview) HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title.string(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            content.previewCaption(units)?.let {
                Text(
                    it.string(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
        if (chart != null) LineChartUi(chart, Modifier.fillMaxWidth(), height = PREVIEW_CHART_HEIGHT, interactive = false)
        if (runs.isNotEmpty()) RunRows(content, runs)
    }
}

/** A ski day's first runs, one row each between hairlines, and how many more there are. */
@Composable
private fun RunRows(content: ActivityCardContent, runs: ImmutableList<CardRunRow>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        runs.forEachIndexed { i, run ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(run.label.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(run.value.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content.moreRuns()?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val PREVIEW_CHART_HEIGHT = 80.dp
