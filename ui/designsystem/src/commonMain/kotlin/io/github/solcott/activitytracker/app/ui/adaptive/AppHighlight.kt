package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The one look of every background that answers hover, press or selection, other than buttons, navigation indicators, which stay pills: a
 * rounded rectangle ([shape], 12dp on touch screens and 8dp with a pointer) with its content [inset] 12dp from its sides and 8dp from its
 * top and bottom. A row draws it with [highlight], its own click, toggle or select modifier, then [highlightInset].
 */
object AppHighlight {
    /** The highlight's corners: the theme's medium shape, so they tighten with a pointer as the rest of the UI does. */
    val shape: Shape
        @Composable @ReadOnlyComposable get() = MaterialTheme.shapes.medium

    /** Between the highlight's sides and its content. */
    val Horizontal: Dp = 12.dp

    /** Between the highlight's top and bottom and its content. */
    val Vertical: Dp = 8.dp

    /** Between a line of text's highlight and the text above and below it, for a link inside running content. */
    val CompactVertical: Dp = 4.dp

    /** How far a [HighlightPlacement.Gutter] highlight stays inside its row's edges. */
    val Gutter: Dp = 4.dp

    /** A card's side padding: how far a [HighlightPlacement.Fill] highlight reaches past its row, and its content's inset. */
    val CardHorizontal: Dp = 16.dp

    /**
     * Between a [HighlightPlacement.Fill] row's top and bottom and its content: 12dp, so a card's first and last rows keep the room from
     * its edges that the card's own padding gave them before its rows filled it.
     */
    val CardVertical: Dp = 12.dp

    /** The content's padding inside the highlight. */
    val inset: PaddingValues = PaddingValues(horizontal = Horizontal, vertical = Vertical)
}

/** Where a highlight's edges sit against the space its row is given. */
enum class HighlightPlacement {
    /** On the row's edges: the content steps in by the inset. */
    Inside,

    /**
     * Past the row's edges by the inset, so the content stays where the row starts and lines up with a heading or text beside it. For a row
     * in a padded column or card.
     */
    Bleed,

    /**
     * [AppHighlight.Gutter] inside the row's edges, so the content sits [AppHighlight.Gutter] plus the inset (16dp) in. For a row that
     * spans a list's full width.
     */
    Gutter,

    /**
     * Past the row's edges by a card's side padding ([AppHighlight.CardHorizontal]), with square corners, for a row spanning a card's width
     * in a card padded 16dp at the sides and nothing above or below (a card's toggle or header row, a strip, a row of a card of rows). It
     * reaches the card's edges, the card's own clip rounds the corners it touches (DESIGN.md "Card rows"), and given the same placement its
     * [highlightInset] keeps the content where the card's padding puts it. On the page itself ([AppGroup]) there is no card to fill, so it
     * is drawn as [Bleed] is, rounded, with this placement's height.
     */
    Fill,
}

/**
 * Draws [AppHighlight]'s background: placed by [placement], clipped to its shape so the press and hover layer of the click modifier that
 * follows stays inside it, and filled while [selected] (Dusk Slate Container, as a selected chip) or [hovered] (a row whose line on a map
 * is under the pointer). Follow it with the row's click, toggle or select modifier, then [highlightInset].
 */
@Composable
fun Modifier.highlight(
    selected: Boolean = false,
    hovered: Boolean = false,
    placement: HighlightPlacement = HighlightPlacement.Inside,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val onPage = LocalOnPage.current
    val placed =
        when (placement) {
            HighlightPlacement.Inside -> this
            HighlightPlacement.Bleed -> this.outdent(AppHighlight.Horizontal)
            HighlightPlacement.Gutter -> this.padding(horizontal = AppHighlight.Gutter)
            HighlightPlacement.Fill -> this.outdent(if (onPage) AppHighlight.Horizontal else AppHighlight.CardHorizontal)
        }
    val clipped = if (placement == HighlightPlacement.Fill && !onPage) placed.clipToBounds() else placed.clip(AppHighlight.shape)
    return when {
        selected -> clipped.background(colors.secondaryContainer)
        hovered -> clipped.background(colors.surfaceContainerHigh)
        else -> clipped
    }
}

/**
 * Pads a [highlight]ed row's content by [AppHighlight.inset] and, while it's [clickable], shows the hand cursor over it. It's at least the
 * minimum touch size tall unless [compact], which pads a line of text inside running content by [AppHighlight.CompactVertical] instead, so
 * it keeps its line. A row that opens nothing in some states keeps the same padding with [clickable] false, so it doesn't move. A
 * [HighlightPlacement.Fill] row passes its [placement] so its content keeps the card's 16dp at the sides and 12dp above and below.
 */
@Composable
fun Modifier.highlightInset(
    compact: Boolean = false,
    clickable: Boolean = true,
    placement: HighlightPlacement = HighlightPlacement.Inside,
): Modifier {
    val pointer = if (clickable) handCursor() else this
    val fill = placement == HighlightPlacement.Fill
    val horizontal = if (fill && !LocalOnPage.current) AppHighlight.CardHorizontal else AppHighlight.Horizontal
    return if (compact) {
        pointer.padding(horizontal = horizontal, vertical = AppHighlight.CompactVertical)
    } else {
        val vertical = if (fill) AppHighlight.CardVertical else AppHighlight.Vertical
        pointer.heightIn(min = LocalMinimumInteractiveComponentSize.current).padding(horizontal = horizontal, vertical = vertical)
    }
}

/**
 * A quiet link: a line or row that opens something on [onClick], its highlight drawn past its edges ([HighlightPlacement.Bleed]) so its
 * text stays in line with what's around it. [compact] (the default) keeps a line of running text on its line ([highlightInset]).
 */
@Composable
fun Modifier.quietLink(compact: Boolean = true, onClick: () -> Unit): Modifier =
    highlight(placement = HighlightPlacement.Bleed).clickable(role = Role.Button, onClick = onClick).highlightInset(compact = compact)

/**
 * Widens an element by [by] on each side and draws it that far past the space its parent gives it, so its content stays where it would be
 * without it. Its parent lays it out at its own size.
 */
fun Modifier.outdent(by: Dp): Modifier = outdent(by, by)

/** [outdent] by [start] and [end] apart, for a full-width band in a column that isn't centred. */
fun Modifier.outdent(start: Dp, end: Dp): Modifier = layout { measurable, constraints ->
    val lead = start.roundToPx()
    val extra = lead + end.roundToPx()
    val wide =
        constraints.copy(
            minWidth = constraints.minWidth + extra,
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
        )
    val placeable = measurable.measure(wide)
    layout((placeable.width - extra).coerceAtLeast(0), placeable.height) { placeable.placeRelative(-lead, 0) }
}
