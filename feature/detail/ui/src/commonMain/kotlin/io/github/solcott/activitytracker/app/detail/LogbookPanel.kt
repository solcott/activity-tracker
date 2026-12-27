package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.solcott.activitytracker.app.mentions.LinkedText
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ModerationNotice
import io.github.solcott.activitytracker.app.ui.SummitIcon
import io.github.solcott.activitytracker.app.ui.VenueSwatch
import io.github.solcott.activitytracker.app.ui.VisibilityBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.adaptive.quietLink
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.activityType
import kotlinx.collections.immutable.ImmutableList

/**
 * The activity page's logbook panel (feed/activity-page-layout, DESIGN.md "Logbook panel"): a card topped by an ink rule, holding the
 * kicker (sport and start, the visibility at its end), the title as the page's heading, the author and device, the club event, dive site
 * and description, the hero figures in a ruled grid, and the story line, each item scrolling to its section through [onJump]. It takes the
 * page's own neutrals, never a place sign's colours. A moderation notice on the activity leads the panel. [onTitleLayout] hears where the
 * title is laid out, so the bar can take the title once it has scrolled away. In the web shell the page's heading in the sky holds the
 * title, so the panel leaves it out.
 */
@Composable
internal fun LogbookPanel(
    state: ActivityDetailPage,
    logbook: ActivityLogbook,
    onJump: (String) -> Unit,
    modifier: Modifier = Modifier,
    onTitleLayout: (LayoutCoordinates) -> Unit = {},
) {
    val ink = MaterialTheme.colorScheme.onSurface
    AppCard(modifier.testTag(LogbookTags.PANEL)) {
        Column(
            Modifier.drawBehind { drawRect(ink, size = Size(size.width, TOP_RULE.toPx())) }.padding(top = TOP_RULE),
        ) {
            Column(
                Modifier.padding(start = SIDE, end = SIDE, top = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val activity = state.activity
                ModerationNotice(
                    remember(activity, state.isOwn) { ModerationDecision.of(activity.labels, activity.author.labels, state.isOwn) },
                    state.isOwn,
                    warn = ModerationDecision.warnOf(activity.labels, activity.author.labels),
                )
                Kicker(state, logbook)
                if (LocalWebChrome.current == null) {
                    SelectableText {
                        Text(
                            logbook.title.string(),
                            Modifier.testTag(LogbookTags.TITLE).semantics { heading() }.onPlaced(onTitleLayout),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                AuthorLine(state, logbook)
                ClubEventLine(state, Modifier.padding(top = 2.dp))
                DiveSiteLine(state, Modifier.padding(top = 2.dp))
                val description =
                    remember(state.activity) {
                        state.activity.record.description?.let { MentionText.of(it, state.activity.descriptionFacets) }
                    }
                description?.let {
                    LinkedText(
                        it,
                        onOpen = { target -> state.eventSink(ActivityDetailEvent.OpenMention(target)) },
                        style = MaterialTheme.typography.bodyMedium.copy(color = ink),
                    )
                }
            }
            if (logbook.figures.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FiguresGrid(logbook.figures)
            }
            if (logbook.hasStory) Story(logbook.story, onJump)
        }
    }
}

/**
 * "RIDE · YESTERDAY AT 7:12 AM" in small caps after the sport's icon, the start's narrower visibility beside it, the activity's at the end.
 */
@Composable
private fun Kicker(state: ActivityDetailPage, logbook: ActivityLogbook) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // Drawn in small caps, read as written: "Ride · Yesterday at 7:12 AM, Followers".
    val kicker = logbook.kicker.string()
    val read = LogbookTexts.kickerSpoken(logbook).string()
    Row(
        Modifier.testTag(LogbookTags.KICKER).clearAndSetSemantics { contentDescription = read },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ActivityTypeIcon(state.activity.record.activityType, Modifier.size(16.dp), tint = muted)
            Text(
                kicker.uppercase(),
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.08.em),
                fontWeight = FontWeight.SemiBold,
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            logbook.startMark?.let { VisibilityBadge(it) }
        }
        VisibilityBadge(logbook.visibility)
    }
}

/** The author's avatar and name, in ink, opening their profile through a quiet highlight, then "· Garmin Edge 840" muted. */
@Composable
private fun AuthorLine(state: ActivityDetailPage, logbook: ActivityLogbook) {
    val author = state.activity.author
    val name = logbook.author.string()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.testTag(LogbookTags.AUTHOR).minimumInteractiveComponentSize().quietLink {
                state.eventSink(ActivityDetailEvent.OpenAuthor)
            },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(author, AVATAR, name = name)
            Text(
                name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        logbook.device?.let {
            Text(
                it.string(),
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The hero figures as Stat Blocks in a grid ruled by hairlines: three to a row, two when the panel is narrow or the text is set at 150% or
 * more, and three or fewer in one row of larger figures ("Little data").
 */
@Composable
private fun FiguresGrid(figures: ImmutableList<Figure>) {
    val largeText = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    BoxWithConstraints(Modifier.fillMaxWidth().testTag(LogbookTags.FIGURES)) {
        val fitting = FigureTexts.heroColumns(figures.size, narrow = maxWidth < FigureTexts.HERO_THREE_COLUMNS_WIDTH.dp)
        val columns = if (largeText) fitting.coerceAtMost(2) else fitting
        // A step under the page's other hero figures, so the title, set larger, leads the panel even over a few large figures.
        val hero = heroFigureStyle(figures, maxWidth / columns - CELL_PADDING * 2)
        val style =
            if (hero == MaterialTheme.typography.headlineMedium) MaterialTheme.typography.headlineSmall
            else MaterialTheme.typography.titleLarge
        val rule = MaterialTheme.colorScheme.outlineVariant
        Column {
            figures.chunked(columns).forEachIndexed { r, row ->
                if (r > 0) HorizontalDivider(color = rule)
                Row(Modifier.height(IntrinsicSize.Min)) {
                    repeat(columns) { c ->
                        if (c > 0) VerticalDivider(Modifier.fillMaxHeight(), color = rule)
                        val figure = row.getOrNull(c)
                        if (figure != null) {
                            FigureBlock(figure, style, Modifier.weight(1f).padding(horizontal = CELL_PADDING, vertical = 10.dp))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * The story under a dashed rule, in ink: each item an icon and its text, a button scrolling to its section; only a top 3 medal is amber.
 */
@Composable
private fun Story(story: ImmutableList<LogbookStory>, onJump: (String) -> Unit) {
    val dash = MaterialTheme.colorScheme.outline
    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    dash,
                    Offset(0f, stroke / 2),
                    Offset(size.width, stroke / 2),
                    stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            }
            .padding(horizontal = SIDE - 4.dp),
    ) {
        // Wider than an icon is from its own words, so each trophy reads with the words after it.
        FlowRow(Modifier.testTag(LogbookTags.STORY), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            story.forEach { item ->
                val tint =
                    when (item.kind) {
                        LogbookStoryKind.Places -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                val icon =
                    when (item.kind) {
                        LogbookStoryKind.Venue,
                        LogbookStoryKind.FirstVisits -> null
                        LogbookStoryKind.DistancePrs,
                        LogbookStoryKind.HardestSend,
                        LogbookStoryKind.Prs -> AppIcon.Trophy
                        LogbookStoryKind.Places -> AppIcon.Medal
                        LogbookStoryKind.Segments -> AppIcon.Segment
                        LogbookStoryKind.With -> AppIcon.People
                        LogbookStoryKind.GoalMet -> AppIcon.GoalMet
                    }
                val jump = item.jump
                Row(
                    Modifier.minimumInteractiveComponentSize().then(if (jump != null) Modifier.quietLink { onJump(jump) } else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icon != null) PlatformIcon(icon, null, size = 16.dp, tint = tint)
                    if (item.kind == LogbookStoryKind.FirstVisits) SummitIcon(16.dp, tint)
                    item.venueGlyph?.let { VenueSwatch(it, size = 16.dp) }
                    Text(item.text.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** The panel's test tags. */
internal object LogbookTags {
    const val PANEL = "logbookPanel"
    const val KICKER = "logbookKicker"
    const val TITLE = "logbookTitle"
    const val AUTHOR = "logbookAuthor"
    const val FIGURES = "logbookFigures"
    const val STORY = "logbookStory"
}

/** The ink rule along the panel's top edge. */
private val TOP_RULE = 5.dp
private val SIDE = 16.dp
private val CELL_PADDING = 12.dp
private val AVATAR = 22.dp

/** From this font scale the figures grid drops to two columns, so a label wraps rather than a value. */
private const val LARGE_FONT_SCALE = 1.5f
