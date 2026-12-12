package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SignGrades
import io.github.solcott.activitytracker.app.segment.SignRating
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.map.TrailRatingColors
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.ic_boulder
import io.github.solcott.activitytracker.composeApp.resources.ic_carabiner
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.vectorResource

/** A sign's colours by its look. */
fun PlaceSignLook.colors(): PlaceSignColors =
    when (this) {
        PlaceSignLook.Trail -> PlaceSignColors.Trail
        PlaceSignLook.Paved -> PlaceSignColors.Paved
        PlaceSignLook.Dive -> PlaceSignColors.Dive
        PlaceSignLook.Summit,
        PlaceSignLook.Pass -> PlaceSignColors.Summit
        PlaceSignLook.Crag -> PlaceSignColors.Crag
    }

/**
 * A place page's sign (ui/card-pages, DESIGN.md "Place sign"), heading its map sheet edge to edge: a trail sign in park brown with a routed
 * groove and the rating shapes on a cream tile, a paved sign in asphalt with white edge lines and a dashed yellow centre line between the
 * name and the figures, a dive sign in navy with the diver-down flag, or a summit or pass sign in granite with faint engraved contour rings
 * and a white tile holding the peak or saddle glyph over the elevation (sites/summits), or a crag sign in rust sandstone with faint
 * cross-bedding lines and a cream tile holding the carabiner (a boulder field's boulder) over the grade range (sites/crags). Then its
 * kicker, name (the page's heading) and status badge, its original name when renamed, and its figures as Stat Blocks, each with its detail
 * under it. [lines] are the page's own lines under those (the trails a segment lies on), drawn in the sign's ink. The top margin leaves
 * room for the sheet's grabber. It looks the same in a dark theme, where the paved and dive signs draw a hairline under them to part them
 * from the sheet.
 */
@Composable
fun PlaceSignView(sign: PlaceSign, modifier: Modifier = Modifier, lines: @Composable ColumnScope.() -> Unit = {}) {
    val colors = sign.look.colors()
    val dark = MaterialTheme.colorScheme.surface.luminance() < DARK_SURFACE
    val edge = colors.edge?.takeIf { dark }
    Column(
        modifier.fillMaxWidth().testTag(TestTags.PLACE_SIGN).background(colors.panel).drawBehind {
            when (sign.look) {
                PlaceSignLook.Trail -> routedGroove(colors.detail)
                PlaceSignLook.Paved -> edgeLines(colors.detail)
                PlaceSignLook.Dive -> Unit
                PlaceSignLook.Summit,
                PlaceSignLook.Pass -> contourRings(colors.detail)
                PlaceSignLook.Crag -> crossBedding(colors.detail)
            }
            edge?.let { drawLine(it, Offset(0f, size.height), Offset(size.width, size.height), HAIRLINE.toPx()) }
        },
    ) {
        // The sign above any band, inside its padding: its marks, kicker, name and status, original name, lines and figures.
        Column(Modifier.fillMaxWidth().padding(start = SIDE, end = SIDE, top = TOP, bottom = SIDE)) {
            CompositionLocalProvider(LocalContentColor provides colors.ink) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MARK_GAP)) {
                    if (sign.showsRatings) RatingTile(sign.ratings, sign.ratingsLabel)
                    if (sign.showsFlag) DiveFlag()
                    if (sign.showsTile) ElevationTile(sign, colors)
                    if (sign.showsGrades) GradeTile(sign.grades, colors)
                    Column(Modifier.weight(1f)) {
                        Text(sign.kicker.string(), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        Text(
                            sign.name,
                            Modifier.testTag(TestTags.PLACE_SIGN_NAME).semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = NAME_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // A crag's area, as part of its name (sites/crags).
                        sign.subtitle?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
                    }
                    sign.status?.let { StatusBadge(it, onPanel = colors.ink) }
                }
                sign.original?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
                Column(content = lines)
                if (sign.showsCentreLine) CentreLine()
                if (sign.figures.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(top = if (sign.showsCentreLine) 0.dp else FIGURES_TOP)) {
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

/** The paved sign's dashed yellow centre line, edge to edge as its own row between the name and the figures, so no text runs over it. */
@Composable
private fun CentreLine() {
    Box(
        Modifier.testTag(TestTags.PLACE_SIGN_CENTRE_LINE)
            .padding(top = LINE_ABOVE, bottom = LINE_BELOW)
            .layout { measurable, constraints ->
                // Out past the sign's side padding to its edges.
                val extra = SIDE.roundToPx() * 2
                val placeable =
                    measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .fillMaxWidth()
            .height(CENTRE_LINE_WIDTH)
            .drawBehind {
                val dash = DASH.toPx()
                val gap = DASH_GAP.toPx()
                var x = 0f
                while (x < size.width) {
                    drawRect(PlaceSignColors.CentreLine, Offset(x, 0f), Size(minOf(dash, size.width - x), size.height))
                    x += dash + gap
                }
            },
    )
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
 * A summit's or pass's tile, like a summit benchmark: [colors]' ink holding the peak (or a pass's saddle) glyph over the elevation and its
 * unit in the panel's granite, read as "Elevation 3,582 m"; the glyph alone, unread (the kicker names the kind), without an elevation.
 */
@Composable
private fun ElevationTile(sign: PlaceSign, colors: PlaceSignColors) {
    val elevation = sign.elevation
    val description = elevation?.spoken?.string()
    Column(
        // At least the tile's size, growing with large text rather than clipping the figure.
        Modifier.defaultMinSize(ELEVATION_TILE, ELEVATION_TILE)
            .background(colors.ink, RoundedCornerShape(ELEVATION_TILE_CORNER))
            .padding(TILE_PADDING)
            .testTag(TestTags.PLACE_SIGN_TILE)
            .then(if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
    Column(
        Modifier.defaultMinSize(ELEVATION_TILE, ELEVATION_TILE)
            .background(colors.ink, RoundedCornerShape(ELEVATION_TILE_CORNER))
            .padding(TILE_PADDING)
            .testTag(TestTags.PLACE_SIGN_TILE)
            .then(if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val glyph = if (grades?.hasRange == true) CRAG_GLYPH else CRAG_GLYPH_ALONE
        Icon(
            vectorResource(if (grades?.boulder == true) Res.drawable.ic_boulder else Res.drawable.ic_carabiner),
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

/** The trail sign's routed groove, inset from its edges as a carved sign's border is. */
private fun DrawScope.routedGroove(color: Color) {
    val inset = GROOVE_INSET.toPx()
    drawRoundRect(
        color,
        Offset(inset, inset),
        Size(size.width - inset * 2, size.height - inset * 2),
        CornerRadius(GROOVE_CORNER.toPx()),
        style = Stroke(GROOVE.toPx()),
    )
}

/**
 * The summit sign's engraved contour rings: concentric ellipses around a point beyond its bottom right corner, as a topographic map's
 * contours ring a summit, faint enough to read as texture in the granite.
 */
private fun DrawScope.contourRings(color: Color) {
    val centre = Offset(size.width * RINGS_CENTRE_X, size.height * RINGS_CENTRE_Y)
    val step = RING_STEP.toPx()
    val stroke = Stroke(HAIRLINE.toPx())
    val farthest = maxOf(centre.x, size.width - centre.x) + size.height * RINGS_CENTRE_Y
    clipRect {
        var radius = step
        while (radius < farthest * RINGS_REACH) {
            val ry = radius * RING_FLATTEN
            drawOval(color, Offset(centre.x - radius, centre.y - ry), Size(radius * 2, ry * 2), style = stroke)
            radius += step
        }
    }
}

/** The crag sign's cross-bedding: faint lines sloping gently across the sandstone in sets, as a sandstone face's beds run. */
private fun DrawScope.crossBedding(color: Color) {
    val stroke = HAIRLINE.toPx()
    val step = BED_STEP.toPx()
    clipRect {
        var y = -size.width * BED_SLOPE
        var set = 0
        while (y < size.height + size.width * BED_SLOPE) {
            // Alternate sets lean the other way, as cross-beds do.
            val slope = if (set % 2 == 0) BED_SLOPE else -BED_SLOPE / 2
            drawLine(color, Offset(0f, y), Offset(size.width, y + size.width * slope), stroke)
            y += step
            if ((y / step).toInt() % BED_SET == 0) set++
        }
    }
}

/** The paved sign's white edge lines along its top and bottom, as a road's fog lines run. */
private fun DrawScope.edgeLines(color: Color) {
    val inset = EDGE_LINE_INSET.toPx()
    val width = EDGE_LINE.toPx()
    drawLine(color, Offset(0f, inset), Offset(size.width, inset), width)
    drawLine(color, Offset(0f, size.height - inset), Offset(size.width, size.height - inset), width)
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
private const val RINGS_CENTRE_X = 0.85f
private const val RINGS_CENTRE_Y = 1.2f
private const val RINGS_REACH = 1.5f
private const val RING_FLATTEN = 0.7f
private const val BED_SLOPE = 0.12f
private const val BED_SET = 4

private val SIDE: Dp = 16.dp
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
private val GROOVE: Dp = 2.dp
private val GROOVE_INSET: Dp = 6.dp
private val GROOVE_CORNER: Dp = 16.dp
private val EDGE_LINE: Dp = 2.dp
private val EDGE_LINE_INSET: Dp = 5.dp
private val ELEVATION_TILE: Dp = 56.dp
private val ELEVATION_TILE_CORNER: Dp = 8.dp
private val TILE_PADDING: Dp = 4.dp
private val GLYPH: Dp = 10.dp
private val GLYPH_ALONE: Dp = 18.dp
private val GLYPH_GAP: Dp = 2.dp
private val RING_STEP: Dp = 15.dp
private val BED_STEP: Dp = 9.dp
private val CRAG_GLYPH: Dp = 16.dp
private val CRAG_GLYPH_ALONE: Dp = 26.dp
