@file:Suppress("TooManyFunctions") // The sign and one private piece per tile it may carry.

package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.CragGlyph
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SignChip
import io.github.solcott.activitytracker.app.segment.SignClass
import io.github.solcott.activitytracker.app.segment.SignGrades
import io.github.solcott.activitytracker.app.segment.SignLap
import io.github.solcott.activitytracker.app.segment.SignRating
import io.github.solcott.activitytracker.app.segment.SignSpot
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.map.TrailRatingColors
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.ic_boulder
import io.github.solcott.activitytracker.composeApp.resources.ic_carabiner
import io.github.solcott.activitytracker.composeApp.resources.ic_river
import io.github.solcott.activitytracker.composeApp.resources.ic_spot_kite
import io.github.solcott.activitytracker.composeApp.resources.ic_spot_swim
import io.github.solcott.activitytracker.composeApp.resources.ic_spot_wave
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.vectorResource

/** A sign's colours by its look. */
fun PlaceSignLook.colors(): PlaceSignColors =
    when (this) {
        PlaceSignLook.Trail -> PlaceSignColors.Trail
        PlaceSignLook.Paved,
        PlaceSignLook.Kerb -> PlaceSignColors.Paved
        PlaceSignLook.Dive -> PlaceSignColors.Dive
        PlaceSignLook.Summit,
        PlaceSignLook.Pass -> PlaceSignColors.Summit
        PlaceSignLook.Crag -> PlaceSignColors.Crag
        PlaceSignLook.Water,
        PlaceSignLook.River -> PlaceSignColors.Water
        PlaceSignLook.Venue -> PlaceSignColors.Venue
        PlaceSignLook.Tartan -> PlaceSignColors.Tartan
    }

/**
 * A place page's sign (ui/card-pages, DESIGN.md "Place sign"), heading its map sheet edge to edge: a trail sign in park brown with a routed
 * groove and the rating shapes on a cream tile, a paved sign in asphalt with white edge lines and a dashed yellow centre line between the
 * name and the figures, a dive sign in navy with the diver-down flag, or a summit or pass sign in granite with faint engraved contour rings
 * and a white tile holding the peak or saddle glyph over the elevation (sites/summits), or a crag sign in rust sandstone with faint
 * cross-bedding lines and a cream tile holding the carabiner (a boulder field's boulder) over the grade range (sites/crags), or a water
 * spot's sign in sea-glass teal with faint swell arcs and a light tile holding its glyph over its break or water (sites/water-spots), or a
 * lap track's (segments/lap-tracks): a running track's terracotta tartan with white lane lines, or the asphalt with a red-and-white kerb
 * band, in the centre line's row, and a tile holding the lap oval over the lap. Then its kicker, name (the page's heading) and status
 * badge, its original name when renamed, and its figures as Stat Blocks, each with its detail under it. [lines] are the page's own lines
 * under those (the trails a segment lies on), drawn in the sign's ink. The top margin leaves room for the sheet's grabber. It looks the
 * same in a dark theme, where the paved and dive signs draw a hairline under them to part them from the sheet. With [onSubtitleClick] the
 * line under the name is a link (a route's crag, climbing/route-records). As a [board] (heading a phone's map sheet) it is a free-standing
 * sign with rounded corners, inset on the sheet under its grabber, so its groove follows its own corners rather than the sheet's, and the
 * dark theme's edge goes all the way round it; otherwise it runs edge to edge (the side pane's column).
 */
@Composable
fun PlaceSignView(
    sign: PlaceSign,
    modifier: Modifier = Modifier,
    onSubtitleClick: (() -> Unit)? = null,
    board: Boolean = false,
    lines: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = sign.look.colors()
    val dark = MaterialTheme.colorScheme.surface.luminance() < DARK_SURFACE
    Column(modifier.fillMaxWidth().testTag(TestTags.PLACE_SIGN).signPanel(sign.look, colors, colors.edge?.takeIf { dark }, board)) {
        // The sign above any band, inside its padding: its marks, kicker, name and status, original name, lines and figures.
        Column(Modifier.fillMaxWidth().padding(start = SIDE, end = SIDE, top = if (board) SIDE else TOP, bottom = SIDE)) {
            CompositionLocalProvider(LocalContentColor provides colors.ink) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MARK_GAP)) {
                    Mark(sign, colors)
                    Column(Modifier.weight(1f)) {
                        Text(sign.kicker.string(), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        SelectableText {
                            Text(
                                sign.name,
                                Modifier.testTag(TestTags.PLACE_SIGN_NAME).semantics { heading() },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = NAME_LINES,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // A crag's area, as part of its name (sites/crags).
                        sign.subtitle?.let { Subtitle(it.string(), colors, onSubtitleClick) }
                    }
                    sign.status?.let { StatusBadge(it, onPanel = colors.ink) }
                }
                // A venue's facilities, under its name (sites/venues).
                if (sign.chips.isNotEmpty()) Chips(sign.chips, colors)
                sign.original?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
                Column(content = lines)
                val band = sign.showsCentreLine || sign.showsLaneLines || sign.showsKerb
                when {
                    sign.showsCentreLine -> CentreLine()
                    sign.showsLaneLines -> LaneLines()
                    sign.showsKerb -> KerbBand()
                }
                if (sign.figures.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(top = if (band) 0.dp else FIGURES_TOP)) {
                        sign.figures.forEach { figure ->
                            Column(Modifier.weight(1f)) {
                                AppStat(figure.value.string(), figure.label.string(), labelColor = colors.muted)
                                figure.detail?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall, color = colors.muted) }
                            }
                        }
                    }
                }
            }
        }
        sign.warning?.let { OverheadBand(it, colors) }
    }
}

/** The line under a sign's name, muted, and a link when [onClick] is given (a route's crag, climbing/route-records). */
@Composable
private fun Subtitle(text: String, colors: PlaceSignColors, onClick: (() -> Unit)?) {
    Text(
        text,
        if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick).handCursor() else Modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.muted,
        textDecoration = if (onClick != null) TextDecoration.Underline else null,
    )
}

/**
 * The mark in the sign's leading slot: a lap track's lap tile, a trail's rating tile, a dive's flag, a summit's elevation tile, a crag's
 * grade tile, a water spot's glyph tile or a whitewater section's class tile.
 */
@Composable
private fun Mark(sign: PlaceSign, colors: PlaceSignColors) {
    when {
        sign.showsLap -> sign.lap?.let { LapTile(it, colors) }
        sign.showsRatings -> RatingTile(sign.ratings, sign.ratingsLabel)
        sign.showsFlag -> DiveFlag()
        sign.showsTile -> ElevationTile(sign, colors)
        sign.showsGrades -> GradeTile(sign.grades, colors)
        sign.showsSpot -> sign.spot?.let { SpotTile(it, colors) }
        sign.showsRoof -> RoofTile(colors)
        sign.showsRiverTile -> ClassTile(sign.riverClass, colors)
    }
}

/** The paved sign's dashed yellow centre line, edge to edge as its own row between the name and the figures, so no text runs over it. */
@Composable
private fun CentreLine() {
    SignRow(TestTags.PLACE_SIGN_CENTRE_LINE, CENTRE_LINE_WIDTH) {
        val dash = DASH.toPx()
        val gap = DASH_GAP.toPx()
        var x = 0f
        while (x < size.width) {
            drawRect(PlaceSignColors.CentreLine, Offset(x, 0f), Size(minOf(dash, size.width - x), size.height))
            x += dash + gap
        }
    }
}

/** A running track's white lane lines, thin and parallel, edge to edge in the centre line's row (segments/lap-tracks). */
@Composable
private fun LaneLines() {
    SignRow(TestTags.PLACE_SIGN_LANE_LINES, LANE_LINE * LANES + LANE_GAP * (LANES - 1)) {
        val line = LANE_LINE.toPx()
        val step = line + LANE_GAP.toPx()
        repeat(LANES) { lane -> drawRect(PlaceSignColors.LaneLine, Offset(0f, lane * step), Size(size.width, line)) }
    }
}

/** A velodrome's or circuit's kerb: red and white blocks edge to edge in the centre line's row (segments/lap-tracks). */
@Composable
private fun KerbBand() {
    SignRow(TestTags.PLACE_SIGN_KERB, KERB_HEIGHT) {
        val block = KERB_BLOCK.toPx()
        var x = 0f
        var red = true
        while (x < size.width) {
            drawRect(
                if (red) PlaceSignColors.KerbRed else PlaceSignColors.KerbWhite,
                Offset(x, 0f),
                Size(minOf(block, size.width - x), size.height),
            )
            x += block
            red = !red
        }
    }
}

/** A row of the sign between the name and the figures, [height] tall, drawn by [draw] out past the sign's side padding to its edges. */
@Composable
private fun SignRow(tag: String, height: Dp, draw: DrawScope.() -> Unit) {
    Box(
        Modifier.testTag(tag)
            .padding(top = LINE_ABOVE, bottom = LINE_BELOW)
            .layout { measurable, constraints ->
                // Out past the sign's side padding to its edges.
                val extra = SIDE.roundToPx() * 2
                val placeable =
                    measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .fillMaxWidth()
            .height(height)
            .drawBehind(draw),
    )
}

/**
 * A lap track's tile (segments/lap-tracks): [colors]' ink holding the lap oval over the lap and its unit in the panel's colour, read as
 * "Lap 400 m".
 */
@Composable
private fun LapTile(lap: SignLap, colors: PlaceSignColors) {
    val description = lap.spoken.string()
    SignTile(colors, readAs(description)) {
        Canvas(Modifier.size(LAP_OVAL_WIDTH, LAP_OVAL_HEIGHT)) { lapOval(colors.panel, LAP_OVAL_STROKE.toPx()) }
        Text(
            lap.value.string(),
            Modifier.padding(top = GLYPH_GAP),
            color = colors.panel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(lap.unit.string(), color = colors.panel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** The trail sign's tile: each of [ratings]' shapes on cream, as a trailhead's rating plate shows them, read as [label]. */
@Composable
private fun RatingTile(ratings: ImmutableList<SignRating>, label: AppText?) {
    val description = label?.string().orEmpty()
    val one = ratings.size == 1
    Row(
        Modifier.height(TILE)
            .background(PlaceSignColors.RatingTile, RoundedCornerShape(TILE_CORNER))
            .padding(horizontal = if (one) TILE_INSET else TILE_INSET_MANY)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SHAPE_GAP),
    ) {
        val shape = if (one) SHAPE else SHAPE_MANY
        val palette = TrailRatingColors.ON_LIGHT
        ratings.forEach { rating -> Canvas(Modifier.size(shape)) { ratingShape(rating.rating, palette) } }
    }
}

/**
 * A sign's square tile: [colors]' ink at least the tile's size, growing with large text rather than clipping the figure, its [content]
 * centred and read as [modifier]'s semantics say.
 */
@Composable
private fun SignTile(colors: PlaceSignColors, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        // The tile's tag before [modifier], so semantics that clear it (an unread tile) keep the tag.
        Modifier.defaultMinSize(ELEVATION_TILE, ELEVATION_TILE)
            .background(colors.ink, RoundedCornerShape(ELEVATION_TILE_CORNER))
            .padding(TILE_PADDING)
            .testTag(TestTags.PLACE_SIGN_TILE)
            .then(modifier),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** A tile read as one [description], or as [otherwise] says (its parts by default) when there's none. */
private fun readAs(description: String?, otherwise: Modifier = Modifier): Modifier =
    if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else otherwise

/**
 * A summit's or pass's tile, like a summit benchmark: [colors]' ink holding the peak (or a pass's saddle) glyph over the elevation and its
 * unit in the panel's granite, read as "Elevation 3,582 m"; the glyph alone, unread (the kicker names the kind), without an elevation.
 */
@Composable
private fun ElevationTile(sign: PlaceSign, colors: PlaceSignColors) {
    val elevation = sign.elevation
    val description = elevation?.spoken?.string()
    SignTile(colors, readAs(description)) {
        val glyph = if (elevation == null) GLYPH_ALONE else GLYPH
        Canvas(Modifier.size(glyph * GLYPH_ASPECT, glyph)) { if (sign.showsSaddle) saddle(colors.panel) else peak(colors.panel) }
        if (elevation != null) {
            Text(
                elevation.value.string(),
                Modifier.padding(top = GLYPH_GAP),
                color = colors.panel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(elevation.unit.string(), color = colors.panel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/**
 * A crag's tile, like a topo's grade box: [colors]' ink holding the carabiner (a boulder field's boulder) over the grade range in the
 * panel's rust, read as "Grades 5.10a to 5.13d"; the glyph alone, unread, without grades.
 */
@Composable
private fun GradeTile(grades: SignGrades?, colors: PlaceSignColors) {
    val description = grades?.spoken?.string()
    SignTile(colors, readAs(description)) {
        val glyph = if (grades?.hasRange == true) CRAG_GLYPH else CRAG_GLYPH_ALONE
        Icon(
            cragGlyph(CragTexts.glyph(grades?.boulder == true)),
            contentDescription = null,
            Modifier.size(glyph),
            tint = colors.panel,
        )
        listOfNotNull(grades?.firstLine, grades?.secondLine).forEach {
            Text(it, color = colors.panel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** The diver-down flag: red with a white stripe from top left to bottom right, edged in white. */
@Composable
private fun DiveFlag() {
    Canvas(
        Modifier.size(FLAG_WIDTH, FLAG_HEIGHT)
            .border(FLAG_EDGE, Color.White, RoundedCornerShape(FLAG_CORNER))
            .padding(FLAG_EDGE)
            .clip(RoundedCornerShape(FLAG_CORNER)),
    ) {
        drawRect(PlaceSignColors.FlagRed)
        val band = size.width * FLAG_BAND
        val stripe =
            Path().apply {
                moveTo(0f, 0f)
                lineTo(band, 0f)
                lineTo(size.width, size.height - band * size.height / size.width)
                lineTo(size.width, size.height)
                lineTo(size.width - band, size.height)
                lineTo(0f, band * size.height / size.width)
                close()
            }
        drawPath(stripe, Color.White)
    }
}

/** A rating's shape as trail signs draw it: a white or green circle, a blue square, a black diamond, or two black diamonds. */
private fun DrawScope.ratingShape(rating: TrailRating, palette: TrailRatingColors) {
    val color = palette.line(rating.ordinal)
    val side = size.minDimension
    when (rating) {
        TrailRating.EASIEST -> {
            drawCircle(color, side / 2)
            drawCircle(palette.casing(rating.ordinal), side / 2 - OUTLINE.toPx() / 2, style = Stroke(OUTLINE.toPx()))
        }
        TrailRating.EASY -> drawCircle(color, side / 2)
        TrailRating.INTERMEDIATE -> {
            val inset = side * SQUARE_INSET
            drawRoundRect(color, Offset(inset, inset), Size(side - inset * 2, side - inset * 2), CornerRadius(side * SQUARE_CORNER))
        }
        TrailRating.DIFFICULT -> diamond(color, center, side * DIAMOND)
        TrailRating.EXTREME -> {
            val half = side * DIAMOND / 2
            diamond(color, Offset(center.x - half * DOUBLE_SPREAD, center.y), half * 2 * DOUBLE_SIZE)
            diamond(color, Offset(center.x + half * DOUBLE_SPREAD, center.y), half * 2 * DOUBLE_SIZE)
        }
    }
}

/** A square of side [side] turned on its corner, centred on [at]. */
private fun DrawScope.diamond(color: Color, at: Offset, side: Float) {
    rotate(DIAMOND_TURN, at) { drawRect(color, Offset(at.x - side / 2, at.y - side / 2), Size(side, side)) }
}

private const val DARK_SURFACE = 0.5f
private const val NAME_LINES = 3
private const val FLAG_BAND = 0.24f
private const val SQUARE_INSET = 0.1f
private const val SQUARE_CORNER = 0.08f
private const val DIAMOND = 0.7f
private const val DIAMOND_TURN = 45f
private const val DOUBLE_SPREAD = 0.95f
private const val DOUBLE_SIZE = 0.9f

/**
 * The sign's panel behind its lines: its colour and texture, as a board rounded with its [edge] all the way round, or edge to edge with the
 * edge under it.
 */
private fun Modifier.signPanel(look: PlaceSignLook, colors: PlaceSignColors, edge: Color?, board: Boolean): Modifier {
    val shape = RoundedCornerShape(PLACE_SIGN_BOARD_CORNER)
    // Only a board clips: an edge-to-edge sign's hairline straddles its bottom edge.
    val rounded = if (board) Modifier.clip(shape).then(edge?.let { Modifier.border(HAIRLINE, it, shape) } ?: Modifier) else null
    return then(rounded ?: Modifier).background(colors.panel).drawBehind {
        signTexture(look, colors.detail, board)
        if (!board) edge?.let { drawLine(it, Offset(0f, size.height), Offset(size.width, size.height), HAIRLINE.toPx()) }
    }
}

private val SIDE: Dp = 16.dp

/** A board's corner radius, which its groove is concentric with. */
internal val PLACE_SIGN_BOARD_CORNER: Dp = 16.dp

/** How far a board sits in from the sheet's sides, as the cards under it do. */
internal val PLACE_SIGN_BOARD_INSET: Dp = 16.dp

/** How far below the sheet's top edge a board starts, under the grabber. */
internal val PLACE_SIGN_BOARD_TOP: Dp = 20.dp
private val TOP: Dp = 24.dp
private val MARK_GAP: Dp = 12.dp
private val FIGURES_TOP: Dp = 12.dp
private val HAIRLINE: Dp = 1.dp
private val LINE_ABOVE: Dp = 12.dp
private val LINE_BELOW: Dp = 10.dp
private val CENTRE_LINE_WIDTH: Dp = 4.dp
private val DASH: Dp = 22.dp
private val DASH_GAP: Dp = 14.dp
private val TILE: Dp = 48.dp
private val TILE_CORNER: Dp = 10.dp
private val TILE_INSET: Dp = 8.dp
private val TILE_INSET_MANY: Dp = 10.dp
private val SHAPE: Dp = 32.dp
private val SHAPE_MANY: Dp = 20.dp
private val SHAPE_GAP: Dp = 6.dp
private val OUTLINE: Dp = 2.dp
private val FLAG_WIDTH: Dp = 64.dp
private val FLAG_HEIGHT: Dp = 46.dp
private val FLAG_EDGE: Dp = 3.dp
private val FLAG_CORNER: Dp = 3.dp
private val ELEVATION_TILE: Dp = 56.dp
private val ELEVATION_TILE_CORNER: Dp = 8.dp
private val TILE_PADDING: Dp = 4.dp
private val GLYPH: Dp = 10.dp
private val GLYPH_ALONE: Dp = 18.dp
private val GLYPH_GAP: Dp = 2.dp
private val LANE_LINE: Dp = 2.dp
private val LANE_GAP: Dp = 5.dp
private const val LANES = 3
private val KERB_HEIGHT: Dp = 8.dp
private val KERB_BLOCK: Dp = 16.dp
private val LAP_OVAL_WIDTH: Dp = 20.dp
private val LAP_OVAL_HEIGHT: Dp = 11.dp
private val LAP_OVAL_STROKE: Dp = 2.dp

/**
 * A water spot's tile (sites/water-spots): [colors]' ink holding the spot's glyph over one word of what it is (the break or the water) in
 * the panel's teal, read as "Reef break"; the glyph alone, unread, without the word.
 */
@Composable
private fun SpotTile(spot: SignSpot, colors: PlaceSignColors) {
    val description = spot.spoken?.string()
    SignTile(colors, readAs(description)) {
        Icon(
            spotGlyph(spot.glyph),
            contentDescription = null,
            Modifier.size(if (spot.word != null) CRAG_GLYPH else CRAG_GLYPH_ALONE),
            tint = colors.panel,
        )
        spot.word?.let {
            Text(
                it.string(),
                color = colors.panel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** A venue's tile, the same on every venue (sites/venues): [colors]' ink holding the roof over "Venue"; unread, as the kicker names it. */
@Composable
private fun RoofTile(colors: PlaceSignColors) {
    SignTile(colors, Modifier.clearAndSetSemantics {}) {
        Icon(venueGlyph(VenueGlyph.Roof), contentDescription = null, Modifier.size(ROOF_GLYPH), tint = colors.panel)
        Text(
            VenueTexts.tileWord.string(),
            color = colors.panel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/** A venue's facility chips (sites/venues): each its glyph and word in the panel's colour on the ink, wrapping onto more lines. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(chips: ImmutableList<SignChip>, colors: PlaceSignColors) {
    FlowRow(
        Modifier.padding(top = CHIPS_TOP).testTag(TestTags.PLACE_SIGN_CHIPS),
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
        verticalArrangement = Arrangement.spacedBy(CHIP_GAP),
    ) {
        chips.forEach { chip ->
            Row(
                Modifier.background(colors.ink, RoundedCornerShape(CHIP_CORNER)).padding(horizontal = CHIP_SIDE, vertical = CHIP_END),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CHIP_GLYPH_GAP),
            ) {
                Icon(venueGlyph(chip.glyph), contentDescription = null, Modifier.size(CHIP_GLYPH), tint = colors.panel)
                Text(
                    chip.word.string(),
                    color = colors.panel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private val ROOF_GLYPH: Dp = 22.dp
private val CHIPS_TOP: Dp = 10.dp
private val CHIP_GAP: Dp = 6.dp
private val CHIP_CORNER: Dp = 5.dp
private val CHIP_SIDE: Dp = 8.dp
private val CHIP_END: Dp = 4.dp
private val CHIP_GLYPH: Dp = 14.dp
private val CHIP_GLYPH_GAP: Dp = 4.dp

/**
 * A whitewater section's tile (segments/path-page), the crag's grade tile in foam: [colors]' ink holding the class in Roman numerals over
 * the hardest rapid's in parentheses ("III" over "(IV)") in the panel's sea glass, read as one phrase ("Class III, hardest rapid IV"); the
 * river glyph alone, unread, without a class. Never a trail rating's colours.
 */
@Composable
private fun ClassTile(river: SignClass?, colors: PlaceSignColors) {
    val description = river?.spoken?.string()
    SignTile(colors, readAs(description, otherwise = Modifier.clearAndSetSemantics {})) {
        if (river == null) {
            Icon(spotGlyph(SpotGlyph.River), contentDescription = null, Modifier.size(CRAG_GLYPH_ALONE), tint = colors.panel)
        } else {
            Text(
                river.value,
                color = colors.panel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            river.hardest?.let {
                Text(it, color = colors.panel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** A crag's glyph as a vector: the carabiner, or a boulder field's boulder. */
@Composable
fun cragGlyph(glyph: CragGlyph): ImageVector =
    vectorResource(
        when (glyph) {
            CragGlyph.Carabiner -> Res.drawable.ic_carabiner
            CragGlyph.Boulder -> Res.drawable.ic_boulder
        },
    )

/** A water spot's glyph as a vector: the wave, the kite, the swimmer, or a section's current lines. */
@Composable
fun spotGlyph(glyph: SpotGlyph): ImageVector =
    vectorResource(
        when (glyph) {
            SpotGlyph.Wave -> Res.drawable.ic_spot_wave
            SpotGlyph.Kite -> Res.drawable.ic_spot_kite
            SpotGlyph.Swim -> Res.drawable.ic_spot_swim
            SpotGlyph.River -> Res.drawable.ic_river
        },
    )

private val CRAG_GLYPH: Dp = 16.dp
private val CRAG_GLYPH_ALONE: Dp = 26.dp
