package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.ActivityCardContent
import io.github.solcott.activitytracker.app.activitylist.ActivityCardHead
import io.github.solcott.activitytracker.app.activitylist.CardRunRow
import io.github.solcott.activitytracker.app.activitylist.EffortPicture
import io.github.solcott.activitytracker.app.layout.LayoutSizes
import io.github.solcott.activitytracker.app.mentions.MentionedText
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.text.HighlightLine
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppPageItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.bleedsToPage
import io.github.solcott.activitytracker.app.ui.adaptive.pageBleed
import io.github.solcott.activitytracker.app.ui.chart.EffortPictureHead
import io.github.solcott.activitytracker.app.ui.chart.EffortPictureUi
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.like_content_description
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GroupPartner
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * An activity in a list (feed/feed-cards), the activity page in brief: the author line, the labels' notices, the sport icon and title, a
 * dive's site, the description, its picture edge to edge on a phone ([ActivityCardHead]: the mosaic of route and photos, or the effort
 * picture on the page's ground, or nothing), three figures, the owner's locks, the preview when the picture didn't take it, and one quiet
 * action row (DESIGN.md "Action row"): Like with its count on someone else's activity, the like count alone on the viewer's own, and the
 * comment count, which opens the Comments screen. It sits on the page with no container, a grey band ([divider]) splitting it from the item
 * before.
 */
@Composable
@Suppress("LongParameterList") // What each list varies, and the card's taps.
fun ActivityCard(
    activity: ActivityView,
    onClick: () -> Unit,
    /** Null leaves the author unclickable, e.g. on their own profile. */
    onAuthorClick: (() -> Unit)?,
    /** Null leaves Like out (the viewer's own activities, a page without Like): the like count still shows. */
    onLike: (() -> Unit)?,
    /** Opens the activity's media full screen, at an index. */
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** The viewer's own activity: each detail category stored narrower than it shows a lock. */
    isOwn: Boolean = false,
    /** The viewer revealed its blurred photos on this screen. */
    revealed: Boolean = false,
    onReveal: () -> Unit = {},
    /** Opens the activity's Comments screen from the comment count; null leaves the count unclickable. */
    onOpenComments: (() -> Unit)? = null,
    /** False where its actions don't apply (a dive site's dives, a report's subject): no action row, so nothing looks tappable. */
    showActions: Boolean = true,
    /** It sits under a heading that names its day (the feed's), so it says only the time. */
    underItsDay: Boolean = false,
    /** Whether a grey band splits it from the item before: not for the first of a list or under a heading. */
    divider: Boolean = false,
) {
    val content = remember(activity, isOwn) { ActivityCardContent(activity, isOwn) }
    val units = LocalUnitSystem.current
    AppPageItem(modifier, onClick, divider = divider) {
        // A blurred avatar is revealed on the athlete's profile, which a tap here opens.
        val now = LocalClock.current.now()
        val zone = LocalTimeZone.current
        val detail = if (underItsDay) content.authorDetailUnderItsDay(now, zone) else content.authorDetail(now, zone)
        AuthorHeader(
            activity.author,
            onClick = onAuthorClick,
            beside = { VisibilityBadge(activity.visibilityOrPublic) },
            detail = detail.string(),
        )
        ModerationNotice(content.decision, isOwn, warn = content.warn)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Untitled cards already show the type as their title, so the icon only needs describing when there's a title.
            ActivityTypeIcon(content.type, contentDescription = content.typeDescription()?.string())
            Text(content.title().string(), style = PageRhythm.heading)
        }
        content.diveSite()?.let { DiveSite(it) }
        content.venue()?.let { VenueLine(it, content.venueGlyph()) }
        content.descriptionText()?.let { MentionedText(it, maxLines = 2) }
        val picture = remember(content, units) { content.picture(units) }
        CardPicture(content, picture, onOpenMedia, revealed, onReveal)
        val alone = content.figureStandsAlone(units)
        StatsRow(
            content.stats(units).stats(),
            Modifier.padding(top = 4.dp),
            if (alone) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
        )
        Accomplishments(content)
        if (isOwn) CategoryLocks(remember(activity) { narrowerCategories(activity) })
        if (content.previewBelow && picture != null) CardPreviewBody(content, picture)
        // A shared activity from another app has no likes or comments here, so it has no action row.
        if (showActions && content.offersComments) {
            CardActionRow(
                like = {
                    LikeAction(
                        content.likes(),
                        stringResource(Res.string.like_content_description),
                        onLike,
                        Modifier.testTag(TestTags.CARD_LIKE),
                        liked = content.liked,
                    )
                },
                comment = {
                    CardAction(
                        AppIcon.Comment,
                        content.comments(),
                        content.openComments().string(),
                        onOpenComments,
                        Modifier.testTag(TestTags.CARD_COMMENTS),
                    )
                },
                flush = true,
            )
        } else {
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * The card's picture ([ActivityCardContent.head]), across the page on a phone and as wide as the column otherwise: the mosaic, 200dp tall
 * on a phone and 280dp once the card is as wide as a Medium window's list gives it; or the effort picture on the page, its title and
 * summary at its top; or nothing.
 */
@Composable
private fun CardPicture(
    content: ActivityCardContent,
    picture: EffortPicture?,
    onOpenMedia: (Int) -> Unit,
    revealed: Boolean,
    onReveal: () -> Unit,
) {
    when (content.head) {
        ActivityCardHead.Mosaic -> {
            val record = content.record
            val gaps = remember(record) { record.polylineGaps?.toImmutableList() }
            val clip = if (bleedsToPage) Modifier.pageBleed() else Modifier.clip(AppHighlight.shape)
            MediaMosaicUi(
                content.mosaic,
                content.media,
                onOpen = onOpenMedia,
                modifier = clip.fillMaxWidth().then(CardMosaicHeight),
                // The most it is: CardMosaicHeight holds the mosaic, and the map in it, to the card's own height.
                height = WIDE_MOSAIC_HEIGHT,
                map =
                    record.polyline?.let { polyline ->
                        { mapModifier, mapHeight -> RouteMapTile(polyline, mapHeight, gaps, mapModifier) }
                    },
                blur = content.blur,
                revealed = revealed,
                onReveal = onReveal,
                takenDown = content.takenDown,
                tileShape = RectangleShape,
                gap = HEAD_GAP,
                subject = record.title,
                effort = picture,
            )
        }
        ActivityCardHead.Chart ->
            if (picture != null) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    EffortPictureHead(picture, if (maxWidth >= WIDE_CARD) WIDE_HEAD_CHART_HEIGHT else HEAD_CHART_HEIGHT)
                }
            }
        ActivityCardHead.None -> Unit
    }
}

/** The mosaic's height for the width the card gives it, chosen in layout so a card in a scrolling list needs no subcomposition. */
private val CardMosaicHeight = Modifier.layout { measurable, constraints ->
    val height = (if (constraints.maxWidth >= WIDE_CARD.roundToPx()) WIDE_MOSAIC_HEIGHT else CARD_MOSAIC_HEIGHT).roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** One labelled figure in a [StatsRow]. */
@Immutable data class Stat(val label: String, val value: String)

/**
 * A card's figures in equal columns, each value over its label and left-aligned, so they line up from card to card (feed/feed-cards):
 * thirds, with the columns a card has no figure for left empty. When a figure is wider than its column (a large text size), they spread
 * across the card at their own widths instead, as the iOS card puts them one under another.
 */
@Composable
fun StatsRow(
    stats: ImmutableList<Stat>,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Layout(
        content = { stats.forEach { (label, value) -> AppStat(value, label, valueStyle = valueStyle) } },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = STAT_GAP.roundToPx()
        val columns = maxOf(STAT_COLUMNS, measurables.size)
        val column = ((width - gap * (columns - 1)) / columns).coerceAtLeast(0)
        val fits = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= column }
        val placeables =
            if (fits) {
                measurables.map { it.measure(Constraints(maxWidth = column)) }
            } else {
                var left = width
                measurables.map { measurable ->
                    measurable.measure(Constraints(maxWidth = left.coerceAtLeast(0))).also { left -= it.width }
                }
            }
        layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
            if (fits) {
                placeables.forEachIndexed { index, placeable -> placeable.placeRelative(index * (column + gap), 0) }
            } else {
                val space = if (placeables.size > 1) (width - placeables.sumOf { it.width }).coerceAtLeast(0) / (placeables.size - 1) else 0
                var x = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(x, 0)
                    x += placeable.width + space
                }
            }
        }
    }
}

private const val STAT_COLUMNS = 3
private val STAT_GAP = 12.dp

/** A dive's site, by name, with a location pin. */
@Composable
fun DiveSite(name: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        PlatformIcon(AppIcon.Place, contentDescription = null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The indoor venue an activity was at (sites/venues), by name, with its 16dp steel swatch, in a dive site's place. */
@Composable
fun VenueLine(name: String, glyph: VenueGlyph, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        VenueSwatch(glyph, size = 16.dp)
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Whom an activity was done with (feed/group-activities): "with Bob", "with Bob and Carol", or "with Bob and 2 others". */
@Composable fun togetherWith(partners: ImmutableList<GroupPartner>): String = ActivityCardContent.togetherWith(partners)?.string().orEmpty()

/**
 * What a card with a route shows under its figures ([ActivityCardContent.previewBelow]), set apart by a hairline: a ski day's first runs by
 * name, or the effort picture on the card itself, lower than one that heads a card.
 */
@Composable
private fun CardPreviewBody(content: ActivityCardContent, picture: EffortPicture, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        if (content.listsRuns) {
            Text(picture.title.string(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            RunRows(content, remember(content, units) { content.runRows(units).toImmutableList() })
        } else {
            EffortPictureUi(picture, PREVIEW_CHART_HEIGHT)
        }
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

/** The chart that heads a card with no route or photos: taller than under the figures, as it's the card's picture. */
private val HEAD_CHART_HEIGHT = 120.dp

/** The same on a card at least [WIDE_CARD] wide, so it isn't a thin band. */
private val WIDE_HEAD_CHART_HEIGHT = 200.dp

/** A card's mosaic height in a Compact window (feed/feed-cards), lower than the page's so a card stays a summary. */
val CARD_MOSAIC_HEIGHT = LayoutSizes.CARD_MOSAIC_HEIGHT.dp

/** A card's mosaic height from a Medium window, so a wide card's picture isn't a thin band. */
val WIDE_MOSAIC_HEIGHT = LayoutSizes.WIDE_MOSAIC_HEIGHT.dp

/** See [LayoutSizes.WIDE_CARD_WIDTH]. */
private val WIDE_CARD = LayoutSizes.WIDE_CARD_WIDTH.dp

/** Between the mosaic's tiles on a card, where they sit flush to its edges. */
private val HEAD_GAP = 4.dp

/** What the activity achieved, under its figures: its highlights, then the goals it met. */
@Composable
private fun Accomplishments(content: ActivityCardContent) {
    content.highlights()?.let { HighlightsLine(it) }
    content.goalsMet()?.let { GoalsMetLine(it.string()) }
}

/**
 * What the activity was to its athlete (feed/feed-cards): a record's solid badge and trophy, then its words, or a first visit's summit icon
 * and words, then how many more, muted. The parts wrap when they don't fit, so a long name shows whole; read as one phrase.
 */
@Composable
private fun HighlightsLine(line: HighlightLine) {
    val spoken = line.spoken.string()
    val ink = MaterialTheme.colorScheme.onSurface
    FlowRow(
        Modifier.testTag(TestTags.CARD_HIGHLIGHTS).clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        line.badge?.let { MarkBadge(it.string(), icon = AppIcon.Trophy, solid = true) }
        line.words?.let { words ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (line.badge == null) SummitIcon(16.dp, ink)
                Text(words.string(), style = MaterialTheme.typography.labelMedium, color = ink)
            }
        }
        line.more?.let {
            Text(it.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The goals the activity met (goals/goal-met-marks): the flag and its words, in ink, never the kudos colour. */
@Composable
private fun GoalsMetLine(text: String) {
    Row(
        Modifier.testTag(TestTags.CARD_GOALS_MET),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(AppIcon.GoalMet, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurface)
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
