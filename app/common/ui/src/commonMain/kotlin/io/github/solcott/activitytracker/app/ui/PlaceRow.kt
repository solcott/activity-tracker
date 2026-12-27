package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.PlaceLineEnd
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allDrawableResources
import io.github.solcott.activitytracker.composeApp.resources.line_arrow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource

/**
 * A place in a list (DESIGN.md "Place row"): its [mark] (a trail's rating swatch or a dive site's ring), its [name], the muted [line] of
 * what it is (none for a place that's gone), how far away it is or its length trailing as [value] over unit, then any trailing [control].
 * It fills its card (Card rows): give the click, selection and hover modifiers through [modifier] ([selectablePlace]). [showUnrated] gives
 * an unrated trail the map's grey line, where its row stands among other places' marks (places/explore). A [note] sits muted under the line
 * ("First time", sites/summits).
 */
@Composable
fun PlaceRow(
    name: AppText,
    line: AppText?,
    modifier: Modifier = Modifier,
    mark: BrowseMark? = null,
    value: ValueParts? = null,
    lineEnd: PlaceLineEnd? = null,
    showUnrated: Boolean = false,
    note: AppText? = null,
    control: (@Composable () -> Unit)? = null,
) {
    val nameStyle = MaterialTheme.typography.bodyLarge
    AppItemRow(
        title = { Text(name.string(), style = nameStyle, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = modifier,
        placement = null,
        lineSpacing = 0.dp,
        leading =
            if (mark != null && (showUnrated || mark.draws)) {
                {
                    // Centred on the name's first line, so a wrapped name and the line under it start under the name; as wide as a
                    // swatch, so a ring's or an unrated row's name lines up with a trail's. An amenity's tile is larger, and its rows
                    // are only ever beside other amenities', so its slot is the tile's.
                    val amenity = mark is BrowseMark.Amenity || mark is BrowseMark.Rapid
                    val nameLine = with(LocalDensity.current) { nameStyle.lineHeight.toDp() }
                    Box(
                        Modifier.align(Alignment.Top)
                            .width(if (amenity) AMENITY_TILE else MARK_SLOT)
                            .height(if (amenity) maxOf(nameLine, AMENITY_TILE) else nameLine),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlaceMark(mark, showUnrated = showUnrated)
                    }
                }
            } else null,
        trailing = {
            if (value != null) {
                AppStat(
                    value.value.string(),
                    value.unit.string(),
                    valueStyle = MaterialTheme.typography.titleSmall,
                    horizontalAlignment = Alignment.End,
                )
            }
            control?.invoke()
        },
    ) {
        if (line != null) {
            PlaceLine(line, lineEnd)
        }
        note?.let {
            Text(it.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * A row's muted [line], ending with [end]'s glyph and words after a dot when it has one ("… · ❄ Winter only"). The glyph and its words are
 * one inline placeholder measured to fit them, so a wrap breaks only before them (after the dot) and never between the glyph and its words:
 * Skia allows a break after an inline placeholder whatever character follows it.
 */
@Composable
private fun PlaceLine(line: AppText, end: PlaceLineEnd?) {
    val text = line.string()
    val style = MaterialTheme.typography.bodyMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    if (end == null) {
        Text(text, style = style, color = color, maxLines = LINE_LIMIT, overflow = TextOverflow.Ellipsis)
        return
    }
    val icon = Res.allDrawableResources[end.icon]
    val words = end.text.string()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val wordsWidth = remember(words, style, density) { measurer.measure(words, style, maxLines = 1, softWrap = false).size.width }
    val endWidth =
        with(density) {
            val glyph = if (icon != null) style.fontSize.toPx() * (1 + GLYPH_GAP_EM) else 0f
            // A hair over the measured words, so rounding never pushes the last letter out of its slot.
            (glyph + wordsWidth + 1).toSp()
        }
    val content = buildAnnotatedString {
        // The dot stays with the line, so the end never starts a line with it.
        append(text)
        append("\u00A0· ")
        appendInlineContent(LINE_END, if (icon != null) "❄ $words" else words)
    }
    val ending =
        mapOf(
            LINE_END to
                InlineTextContent(Placeholder(endWidth, style.lineHeight, PlaceholderVerticalAlign.TextCenter)) {
                    // The line's own text already reads the end (its alternate text), so the drawn piece says nothing again.
                    Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            Icon(
                                painterResource(icon),
                                contentDescription = null,
                                Modifier.size(with(density) { style.fontSize.toDp() }),
                                tint = color,
                            )
                            Spacer(Modifier.width(with(density) { (style.fontSize * GLYPH_GAP_EM).toDp() }))
                        }
                        Text(words, style = style, color = color, maxLines = 1, softWrap = false)
                    }
                },
        )
    Text(
        content,
        style = style,
        color = color,
        maxLines = LINE_LIMIT,
        overflow = TextOverflow.Ellipsis,
        inlineContent = ending,
    )
}

private const val LINE_END = "lineEnd"

/** The most lines a row's muted line takes, with or without an end, as the iOS row's: room for the end to wrap onto a line of its own. */
private const val LINE_LIMIT = 3

/** The space between the end's glyph and its words, as a share of the line's font size (a no-break space's width). */
private const val GLYPH_GAP_EM = 0.28f

/** Whether this mark draws anything: an unrated line has no swatch, so its row leaves no room for one unless asked. */
private val BrowseMark.draws: Boolean
    get() = this !is BrowseMark.Line || rating != null

/**
 * A place's mark: a trail's rating swatch (nothing when unrated, unless [showUnrated]), a dive site's violet ring, holding cave diving's
 * line arrow at a cave or cavern (cave-dive-sites; decorative, since the row's line names the type), a summit's or pass's granite swatch,
 * or an amenity's neutral tile holding its glyph (places/amenities), or a graded rapid's class numeral in its place.
 */
@Composable
fun PlaceMark(mark: BrowseMark, modifier: Modifier = Modifier, showUnrated: Boolean = false) {
    when (mark) {
        is BrowseMark.Line -> RatingSwatch(mark.rating, modifier, showUnrated)
        is BrowseMark.Site -> SiteRing(mark.overhead, modifier)
        is BrowseMark.Summit -> SummitSwatch(pass = mark.pass, modifier)
        is BrowseMark.Crag -> CragSwatch(boulder = mark.boulder, modifier)
        is BrowseMark.Water -> WaterSwatch(mark.glyph, modifier)
        is BrowseMark.Venue -> VenueSwatch(mark.glyph, modifier)
        is BrowseMark.Amenity -> AmenityTile(mark.glyph, modifier)
        is BrowseMark.Rapid -> RapidTile(mark.numeral, modifier)
    }
}

/** A surf or swim spot's sea-glass swatch holding its glyph in the sign's ink (sites/water-spots; the summit swatch's rule). */
@Composable
private fun WaterSwatch(glyph: SpotGlyph, modifier: Modifier = Modifier) {
    val colors = PlaceSignColors.Water
    Box(
        modifier.size(SITE_RING).background(colors.panel, RoundedCornerShape(CRAG_SWATCH_CORNER)).testTag(TestTags.PLACE_MARK_WATER),
        contentAlignment = Alignment.Center,
    ) {
        Icon(spotGlyph(glyph), contentDescription = null, Modifier.size(CRAG_GLYPH), tint = colors.ink)
    }
}

/** A crag's sandstone swatch holding the carabiner, or a boulder field's boulder, in cream (sites/crags; the summit swatch's rule). */
@Composable
private fun CragSwatch(boulder: Boolean, modifier: Modifier = Modifier) {
    val colors = PlaceSignColors.Crag
    Box(
        modifier.size(SITE_RING).background(colors.panel, RoundedCornerShape(CRAG_SWATCH_CORNER)).testTag(TestTags.PLACE_MARK_CRAG),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            cragGlyph(CragTexts.glyph(boulder)),
            contentDescription = null,
            Modifier.size(CRAG_GLYPH),
            tint = colors.ink,
        )
    }
}

/** A dive site's violet ring, with the line arrow inside it when [overhead]. */
@Composable
private fun SiteRing(overhead: Boolean, modifier: Modifier = Modifier) {
    val violet = MaterialTheme.colorScheme.primary
    Box(
        modifier.size(SITE_RING).border(SITE_RING_WIDTH, violet, CircleShape).testTag(TestTags.PLACE_MARK_SITE),
        contentAlignment = Alignment.Center,
    ) {
        if (overhead) {
            Icon(
                vectorResource(Res.drawable.line_arrow),
                contentDescription = null,
                Modifier.size(LINE_ARROW).testTag(TestTags.PLACE_MARK_LINE_ARROW),
                tint = violet,
            )
        }
    }
}

/**
 * A browse row's click, selection and hover, filling its card (Card rows): marked while [selected], highlighted while the map's pointer is
 * on its line ([hover] holds [key]); a tap selects it on a touch screen ([onTap]) and a click opens it with a pointer ([onOpen]).
 */
@Composable
fun Modifier.selectablePlace(
    key: String,
    selected: Boolean,
    hover: MapBrowseHover,
    onTap: () -> Unit,
    onOpen: () -> Unit,
): Modifier {
    val touch = LocalUiPlatform.current.isMobile
    return this.highlight(selected = selected, hovered = hover.uri == key, placement = HighlightPlacement.Fill)
        .mapBrowseHover(hover, key)
        .semantics { this.selected = selected }
        .clickable(role = Role.Button, onClickLabel = MapBrowseTexts.rowAction(selected, touch).string()) {
            if (touch) onTap() else onOpen()
        }
        .highlightInset(placement = HighlightPlacement.Fill)
}

/**
 * One row of a card of rows drawn a row at a time in a lazy list: the card's ground and hairline, its corners rounded on the [first] and
 * [last] rows, a divider over every row but the first, and the card's 16dp side padding, so a [HighlightPlacement.Fill] row reaches its
 * edges. It sits [side] in from the list's sides: 16dp, or none in a list that already insets its content (a page's own padding).
 */
@Composable
fun Modifier.lazyCardRow(first: Boolean, last: Boolean, side: Dp = CARD_SIDE): Modifier {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val ground = AppCardColors.container
    val radius = CARD_RADIUS
    val shape =
        RoundedCornerShape(
            topStart = if (first) radius else 0.dp,
            topEnd = if (first) radius else 0.dp,
            bottomStart = if (last) radius else 0.dp,
            bottomEnd = if (last) radius else 0.dp,
        )
    return this.padding(horizontal = side)
        .clip(shape)
        .background(ground)
        .drawWithContent {
            drawContent()
            // The card's hairline: its sides on every row, its top on the first and its bottom on the last, as one card's border; the
            // rows between keep the card's dividers.
            val stroke = 1.dp.toPx()
            val reach = if (first) 0f else stroke * 2
            val below = if (last) 0f else stroke * 2
            val outer = shape.createOutline(Size(size.width, size.height + reach + below), layoutDirection, this)
            clipRect {
                translate(top = -reach) { drawOutline(outer, outline, style = Stroke(stroke * 2)) }
                if (!first) drawLine(outline, Offset(0f, 0f), Offset(size.width, 0f), stroke)
            }
        }
        .padding(horizontal = CARD_SIDE)
}

private val SITE_RING = 22.dp
private val SITE_RING_WIDTH = 2.5.dp
private val LINE_ARROW = 14.dp
private val CRAG_SWATCH_CORNER = 5.dp
private val CRAG_GLYPH = 15.dp

/** The mark's slot, as wide as the widest mark (a site's ring), so every row's name lines up. */
private val MARK_SLOT = maxOf(SWATCH_LENGTH, SITE_RING)
private val CARD_RADIUS = 16.dp
private val CARD_SIDE = 16.dp
