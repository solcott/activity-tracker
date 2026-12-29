package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.layout.LayoutSizes
import io.github.solcott.activitytracker.app.mentions.LinkedText
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.CategoryLock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MOSAIC_HEIGHT
import io.github.solcott.activitytracker.app.ui.SummitIcon
import io.github.solcott.activitytracker.app.ui.VenueSwatch
import io.github.solcott.activitytracker.app.ui.VisibilityBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.HeaderColors
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.pageColors
import io.github.solcott.activitytracker.app.ui.adaptive.quietLink
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.activityType
import kotlinx.collections.immutable.ImmutableList

/**
 * How a header is laid out in its page: whether its picture stands [beside] its words (from 600dp) or over or under them, how far the
 * page's column is from the header's edges at its [start] and [end], and whether it is [titled] or the page's heading over it holds the
 * title (the web's, which has no back button to share a line with).
 */
@Immutable internal data class HeaderLayout(val beside: Boolean, val start: Dp, val end: Dp, val titled: Boolean = true)

/**
 * The activity page's header (feed/activity-page-layout, DESIGN.md "Activity header"): a band of the app's dusk violet across the page, or
 * of the site's sky on the web, holding the activity's picture and what names and sums it up: the title as the page's heading, the author
 * with the start and device, the club event, dive site and description, the hero figures and the story, each item scrolling to its section
 * through [onJump]. A route or photos lead it on a phone and an effort picture follows its figures; from 600dp either stands over the
 * page's trailing column, the route and photos in a rounded frame ([FramedMosaic]). [onPicture] opens the section the effort picture is
 * drawn from, and [onTitleLayout] hears where the title is laid out, so the bar can take it once it has scrolled away.
 */
@Composable
internal fun ActivityHeader(
    state: ActivityDetailPage,
    logbook: ActivityLogbook,
    layout: HeaderLayout,
    onJump: (String) -> Unit,
    onPicture: (PageJump) -> Unit,
    modifier: Modifier = Modifier,
    onTitleLayout: (LayoutCoordinates) -> Unit = {},
) {
    // The map belongs to the page's basemap, light or dark, whatever the header is drawn in.
    val page = pageColors()
    val picture = rememberHeaderPicture(state)
    HeaderColors {
        val band = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).testTag(HeaderTags.HEADER)
        if (layout.beside && picture != null) {
            BesidePicture(
                layout,
                modifier = band,
                words = { HeaderWords(state, logbook, onJump, onTitleLayout, layout.titled, PaddingValues()) },
                picture = { height ->
                    if (picture.mosaic != null) FramedMosaic(state, picture, page, height, onPicture)
                    else HeaderEffort(state, picture, onPicture)
                },
            )
        } else {
            Column(band) {
                val mosaic = picture?.takeIf { it.mosaic != null }
                if (mosaic != null) {
                    if (!layout.titled) Spacer(Modifier.height(HEADING_GAP))
                    HeaderMosaic(state, mosaic, page, MOSAIC_HEIGHT, onPicture)
                }
                val top = if (layout.titled || mosaic != null) WORDS_GAP else 0.dp
                val padding = PaddingValues(start = layout.start, top = top, end = layout.end, bottom = WORDS_GAP)
                HeaderWords(state, logbook, onJump, onTitleLayout, layout.titled, padding) {
                    if (picture != null && picture.mosaic == null) {
                        HeaderEffort(state, picture, onPicture, Modifier.padding(top = 12.dp, bottom = 8.dp))
                    }
                }
            }
        }
    }
}

/**
 * [words] on the leading side and [picture] over the page's trailing column ([SidePaneWidth], or less in a narrower window), its foot
 * [WIDE_GAP] clear of the header's. The picture is asked to be as tall as the words, within [FRAME_HEIGHTS], so a long description doesn't
 * stretch it.
 */
@Composable
private fun BesidePicture(
    layout: HeaderLayout,
    words: @Composable () -> Unit,
    picture: @Composable (height: Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    SubcomposeLayout(modifier) { constraints ->
        val width = constraints.maxWidth
        val start = layout.start.roundToPx()
        val end = layout.end.roundToPx()
        val gap = COLUMN_GAP.roundToPx()
        val top = (if (layout.titled) WIDE_GAP else HEADING_GAP).roundToPx()
        val room = (width - start - end).coerceAtLeast(0)
        val beside = minOf(TRAILING_WIDTH.roundToPx(), (room - gap).coerceAtLeast(0) / 2)
        val text = subcompose(0, words).map { it.measure(Constraints.fixedWidth((room - gap - beside).coerceAtLeast(0))) }
        val said = text.maxOfOrNull { it.height } ?: 0
        val drawn = subcompose(1) { picture(said.toDp().coerceIn(FRAME_HEIGHTS)) }.map { it.measure(Constraints.fixedWidth(beside)) }
        val height = top + maxOf(said, drawn.maxOfOrNull { it.height } ?: 0) + WIDE_GAP.roundToPx()
        layout(width, height) {
            text.forEach { it.placeRelative(start, top) }
            drawn.forEach { it.placeRelative(width - end - beside, top) }
        }
    }
}

/**
 * Everything in the header but its picture, in the order the page is read, from the title when [titled]; [after] is what a phone puts under
 * the story.
 */
@Composable
private fun HeaderWords(
    state: ActivityDetailPage,
    logbook: ActivityLogbook,
    onJump: (String) -> Unit,
    onTitleLayout: (LayoutCoordinates) -> Unit,
    titled: Boolean,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    after: @Composable () -> Unit = {},
) {
    BoxWithConstraints(modifier.padding(padding)) {
        val roomy = maxWidth >= ROOMY
        Column(Modifier.widthIn(max = WORDS_MAX)) {
            if (titled) {
                Title(
                    state,
                    logbook,
                    if (roomy) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                    onTitleLayout,
                )
            }
            AuthorLine(state, logbook)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ClubEventLine(state)
                DiveSiteLine(state)
                Description(state)
            }
            if (logbook.figures.isNotEmpty()) HeaderFigures(logbook.figures, Modifier.padding(top = 14.dp))
            logbook.typedFigures(LocalUnitSystem.current)?.let {
                Text(
                    it.string(),
                    Modifier.padding(top = 8.dp).testTag(HeaderTags.TYPED),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (logbook.hasStory) Story(logbook.story, onJump, Modifier.padding(top = 6.dp))
            state.page.mapMark?.let { CategoryLock(DetailCategory.MAP, it, Modifier.padding(top = 8.dp)) }
            after()
        }
    }
}

@Composable
private fun Title(state: ActivityDetailPage, logbook: ActivityLogbook, style: TextStyle, onTitleLayout: (LayoutCoordinates) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // On the title's first line, however many it takes.
        val line = with(LocalDensity.current) { style.lineHeight.toDp() }
        Box(Modifier.height(line), contentAlignment = Alignment.Center) {
            ActivityTypeIcon(state.activity.record.activityType, Modifier.size(24.dp), contentDescription = logbook.sport.string())
        }
        SelectableText {
            Text(
                logbook.title.string(),
                Modifier.testTag(HeaderTags.TITLE).semantics { heading() }.onPlaced(onTitleLayout),
                style = style,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * The author's avatar and name over when it started and what recorded it, one quiet button opening their profile, with the start's narrower
 * visibility and the activity's after the line.
 */
@Composable
private fun AuthorLine(state: ActivityDetailPage, logbook: ActivityLogbook) {
    val author = state.activity.author
    val name = logbook.author.string()
    Row(
        // Clear of the title when the line wraps past the touch target.
        Modifier.padding(top = 4.dp).testTag(HeaderTags.AUTHOR).minimumInteractiveComponentSize().quietLink {
            state.eventSink(ActivityDetailEvent.OpenAuthor)
        },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(author, AVATAR, name = name)
        Column {
            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                logbook.line?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                logbook.startMark?.let { VisibilityBadge(it) }
                VisibilityBadge(logbook.visibility)
            }
        }
    }
}

@Composable
private fun Description(state: ActivityDetailPage) {
    val description =
        remember(state.activity) { state.activity.record.description?.let { MentionText.of(it, state.activity.descriptionFacets) } }
    description?.let {
        LinkedText(
            it,
            onOpen = { target -> state.eventSink(ActivityDetailEvent.OpenMention(target)) },
            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        )
    }
}

/**
 * The hero figures as Stat Blocks in even columns with no rules: three to a row, two when the header is narrow or the text is set at 150%
 * or more, three or fewer in one row of larger figures ("Little data"), and four in one row where they fit.
 */
@Composable
private fun HeaderFigures(figures: ImmutableList<Figure>, modifier: Modifier = Modifier) {
    val largeText = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    BoxWithConstraints(modifier.fillMaxWidth().testTag(HeaderTags.FIGURES)) {
        val fitting =
            if (figures.size == FOUR && maxWidth >= FOUR_ACROSS) FOUR
            else FigureTexts.heroColumns(figures.size, narrow = maxWidth < FigureTexts.HERO_THREE_COLUMNS_WIDTH.dp)
        val columns = if (largeText) fitting.coerceAtMost(2) else fitting
        // A step under the page's other hero figures, so the title, set larger, leads the header even over a few large figures.
        val hero = heroFigureStyle(figures, (maxWidth - FIGURE_GAP * (columns - 1)) / columns)
        val style =
            if (hero == MaterialTheme.typography.headlineMedium) MaterialTheme.typography.headlineSmall
            else MaterialTheme.typography.titleLarge
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            figures.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(FIGURE_GAP)) {
                    row.forEach { FigureBlock(it, style, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The story, in white: each item an icon and its text, a button scrolling to its section; only a top 3 medal is amber. */
@Composable
private fun Story(story: ImmutableList<LogbookStory>, onJump: (String) -> Unit, modifier: Modifier = Modifier) {
    // Wider than an icon is from its own words, so each trophy reads with the words after it.
    FlowRow(modifier.testTag(HeaderTags.STORY), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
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

/** The header's test tags. */
internal object HeaderTags {
    const val HEADER = "activityHeader"
    const val FRAME = "activityHeaderFrame"
    const val TITLE = "activityTitle"
    const val AUTHOR = "activityAuthor"
    const val FIGURES = "activityFigures"
    const val STORY = "activityStory"
    const val TYPED = "activityTypedFigures"
}

private val AVATAR = 36.dp
private val FIGURE_GAP = 16.dp

/** Four figures stand in one row from this width. */
private const val FOUR = 4
private val FOUR_ACROSS = 480.dp

/** The header's top and foot with its picture beside its words. */
private val WIDE_GAP = 24.dp

/** The words' top and foot on a phone. */
private val WORDS_GAP = 16.dp

/** Under a heading that holds the title (the web's), which has a gap of its own. */
private val HEADING_GAP = 8.dp

/** The picture beside the words is over the trailing column's own content, and as far from the words as the columns are apart. */
private val TRAILING_WIDTH = SidePaneWidth - CARD_PADDING * 2
private val COLUMN_GAP = CARD_PADDING * 2

/** How tall a framed picture may be: never a sliver, nor stretched by a long description. */
private val FRAME_HEIGHTS = 270.dp..360.dp

/** From this width the words take more room and a larger title; wider than [WORDS_MAX] they would be too long to read. */
private val ROOMY = 440.dp
private val WORDS_MAX = LayoutSizes.HEADER_WORDS_MAX_WIDTH.dp

/** From this font scale the figures drop to two columns, so a label wraps rather than a value. */
private const val LARGE_FONT_SCALE = 1.5f

/** Whether the page's heading holds the activity's title and sport, on the line of its actions: in the web shell (ui/web-shell). */
@Composable @ReadOnlyComposable internal fun headingHoldsTitle(): Boolean = LocalWebChrome.current != null
