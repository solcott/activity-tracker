package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.PlaceLineEnd
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allDrawableResources
import io.github.solcott.activitytracker.composeApp.resources.line_arrow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource

/**
 * A place in a list (DESIGN.md "Place row"): its [mark] (a trail's rating swatch or a dive site's ring), its [name], the muted [line] of
 * what it is (none for a place that's gone), how far away it is or its length trailing as [value] over unit, then any trailing [control].
 * It fills its card (Card rows): give the click, selection and hover modifiers through [modifier] ([selectablePlace]).
 */
@Composable
fun PlaceRow(
    name: AppText,
    line: AppText?,
    modifier: Modifier = Modifier,
    mark: BrowseMark? = null,
    value: ValueParts? = null,
    lineEnd: PlaceLineEnd? = null,
    control: (@Composable () -> Unit)? = null,
) {
    val nameStyle = MaterialTheme.typography.bodyLarge
    AppItemRow(
        title = { Text(name.string(), style = nameStyle, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = modifier,
        placement = null,
        lineSpacing = 0.dp,
        leading =
            if (mark != null && mark.draws) {
                {
                    // Centred on the name's first line, so a wrapped name and the line under it start under the name; as wide as a
                    // swatch, so a ring's or an unrated row's name lines up with a trail's.
                    Box(
                        Modifier.align(Alignment.Top).width(MARK_SLOT).height(with(LocalDensity.current) { nameStyle.lineHeight.toDp() }),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlaceMark(mark)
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
    }
}

/** A row's muted [line], ending with [end]'s glyph and words after a dot when it has one ("… · ❄ Winter only"). */
@Composable
private fun PlaceLine(line: AppText, end: PlaceLineEnd?) {
    val text = line.string()
    val icon = end?.let { Res.allDrawableResources[it.icon] }
    val content =
        if (end == null) AnnotatedString(text)
        else
            buildAnnotatedString {
                // The dot stays with the line and the glyph with its words, so a wrap breaks only after the dot.
                append(text)
                append("\u00A0· ")
                if (icon != null) {
                    appendInlineContent(LINE_GLYPH, "❄")
                    append("\u00A0")
                }
                append(end.text.string())
            }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val glyphs =
        if (icon == null) emptyMap()
        else
            mapOf(
                LINE_GLYPH to
                    InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
                        Icon(painterResource(icon), contentDescription = null, tint = color)
                    },
            )
    Text(
        content,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        // A line with an end may take a third line rather than cut the end off.
        maxLines = if (end == null) 2 else 3,
        overflow = TextOverflow.Ellipsis,
        inlineContent = glyphs,
    )
}

private const val LINE_GLYPH = "glyph"

/** Whether this mark draws anything: an unrated line has no swatch, so its row leaves no room for one. */
private val BrowseMark.draws: Boolean
    get() = this !is BrowseMark.Line || rating != null

/**
 * A place's mark: a trail's rating swatch (nothing when unrated), a dive site's violet ring, holding cave diving's line arrow at a cave or
 * cavern (cave-dive-sites; decorative, since the row's line names the type), or a summit's or pass's granite swatch.
 */
@Composable
fun PlaceMark(mark: BrowseMark, modifier: Modifier = Modifier) {
    when (mark) {
        is BrowseMark.Line -> RatingSwatch(mark.rating, modifier)
        is BrowseMark.Site -> SiteRing(mark.overhead, modifier)
        is BrowseMark.Summit -> SummitSwatch(pass = mark.pass, modifier)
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
        .clickable(onClickLabel = MapBrowseTexts.rowAction(selected, touch).string()) { if (touch) onTap() else onOpen() }
        .highlightInset(placement = HighlightPlacement.Fill)
}

/**
 * One row of a card of rows drawn a row at a time in a lazy list: the card's ground and hairline, its corners rounded on the [first] and
 * [last] rows, a divider over every row but the first, and the card's 16dp side padding, so a [HighlightPlacement.Fill] row reaches its
 * edges. It sits 16dp in from the list's sides.
 */
@Composable
fun Modifier.lazyCardRow(first: Boolean, last: Boolean): Modifier {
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
    return this.padding(horizontal = CARD_SIDE)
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

/** The mark's slot, as wide as the widest mark (a site's ring), so every row's name lines up. */
private val MARK_SLOT = maxOf(SWATCH_LENGTH, SITE_RING)
private val CARD_RADIUS = 16.dp
private val CARD_SIDE = 16.dp
