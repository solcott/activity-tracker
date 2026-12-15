package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_bike_repair
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_dive_centre
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_hut
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_parking
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_portage
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_put_in
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_put_in_take_out
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_rapid
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_shelter
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_slipway
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_take_out
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_toilets
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_trailhead
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_viewpoint
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_water
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_waterfall
import io.github.solcott.activitytracker.data.rivers.WhitewaterClass
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource
import org.maplibre.compose.expressions.ast.Expression
import org.maplibre.compose.expressions.dsl.asBoolean
import org.maplibre.compose.expressions.dsl.asNumber
import org.maplibre.compose.expressions.dsl.case
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.dsl.not
import org.maplibre.compose.expressions.dsl.switch
import org.maplibre.compose.expressions.value.ImageValue
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.layers.FeaturesClickHandler
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point

/** An amenity kind's glyph (places/amenities): the Material symbol, or the waterfall drawn for the set. */
@Composable fun amenityGlyph(glyph: AmenityGlyph): ImageVector = vectorResource(amenityDrawable(glyph))

/** [glyph]'s drawable, named as [AmenityGlyph.drawable] names it (the iOS resources are generated from the same files). */
fun amenityDrawable(glyph: AmenityGlyph): DrawableResource =
    when (glyph) {
        AmenityGlyph.Trailhead -> Res.drawable.ic_amenity_trailhead
        AmenityGlyph.Parking -> Res.drawable.ic_amenity_parking
        AmenityGlyph.DrinkingWater -> Res.drawable.ic_amenity_water
        AmenityGlyph.Toilets -> Res.drawable.ic_amenity_toilets
        AmenityGlyph.Shelter -> Res.drawable.ic_amenity_shelter
        AmenityGlyph.Hut -> Res.drawable.ic_amenity_hut
        AmenityGlyph.Viewpoint -> Res.drawable.ic_amenity_viewpoint
        AmenityGlyph.Waterfall -> Res.drawable.ic_amenity_waterfall
        AmenityGlyph.BikeRepair -> Res.drawable.ic_amenity_bike_repair
        AmenityGlyph.Slipway -> Res.drawable.ic_amenity_slipway
        AmenityGlyph.DiveCentre -> Res.drawable.ic_amenity_dive_centre
        AmenityGlyph.PutIn -> Res.drawable.ic_amenity_put_in
        AmenityGlyph.Egress -> Res.drawable.ic_amenity_take_out
        AmenityGlyph.PutInEgress -> Res.drawable.ic_amenity_put_in_take_out
        AmenityGlyph.Portage -> Res.drawable.ic_amenity_portage
        AmenityGlyph.Rapid -> Res.drawable.ic_amenity_rapid
    }

/**
 * An amenity's 26dp neutral tile holding its [glyph] in ink (places/amenities' "Amenity rows read the same everywhere"): never a sign's
 * colours, violet, amber or a water blue. Decorative: the row's title or line names the kind.
 */
@Composable
fun AmenityTile(glyph: AmenityGlyph, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(AMENITY_TILE)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(AMENITY_TILE_CORNER))
            .testTag(TestTags.PLACE_MARK_AMENITY),
        contentAlignment = Alignment.Center,
    ) {
        Icon(amenityGlyph(glyph), contentDescription = null, Modifier.size(AMENITY_TILE_GLYPH), tint = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * A graded rapid's 26dp neutral tile holding its class [numeral] ("IV") bold in ink where an amenity has its glyph (places/amenities),
 * never a trail rating's colours. Decorative: the row reads its class.
 */
@Composable
fun RapidTile(numeral: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(AMENITY_TILE)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(AMENITY_TILE_CORNER))
            .testTag(TestTags.PLACE_MARK_RAPID),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            numeral,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

/**
 * An amenity's disc as a map's preview stand-in draws it (places/amenities' "Amenity marks on a place's map"): 24dp in the surface colour
 * with its [glyph] in ink and the small shadow of the cave line arrow's mark, edged by a hairline so it reads on a dark basemap, ringed in
 * violet while [selected]. A tap calls [onTap]. Hidden from screen readers, as the live map's are: the rows carry them.
 */
@Composable
fun AmenityMapMark(glyph: AmenityGlyph, selected: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier, numeral: String? = null) {
    val disc =
        modifier
            .testTag(TestTags.AMENITY_MAP_MARK)
            .semantics { hideFromAccessibility() }
            .size(AMENITY_DISC)
            .shadow(MARK_SHADOW, CircleShape)
            .background(MaterialTheme.colorScheme.surface, CircleShape)
            .clickable(onClick = onTap)
    Box(
        if (selected) {
            disc.border(SELECTED_RING, MaterialTheme.colorScheme.primary, CircleShape)
        } else {
            disc.border(DISC_EDGE, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        },
        contentAlignment = Alignment.Center,
    ) {
        if (numeral != null) {
            Text(numeral, style = DiscNumeralStyle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        } else {
            Icon(amenityGlyph(glyph), contentDescription = null, Modifier.size(DISC_GLYPH), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * [marks] on a preview canvas fitted to [fitted] with [pad] ([PlacedMarks]), every one a preview has room for since it has no zoom: by
 * [AmenityMark.priority] (the selected one, then the harder rapid), a disc whose centre falls within a disc's width of one kept drops out
 * rather than overlap it, and the selected one draws on top; a tap on one calls [onMark] with its id.
 */
@Composable
internal fun PreviewAmenityMarks(
    marks: ImmutableList<AmenityMark>,
    fitted: ImmutableList<GeoPoint>,
    pad: Dp,
    onMark: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (marks.isEmpty()) return
    val ordered = remember(marks) { AmenityMark.byPriority(marks).toImmutableList() }
    val points = remember(ordered) { ordered.map { it.point }.toImmutableList() }
    PlacedMarks(points, fitted, pad, modifier, apart = AMENITY_DISC) { i ->
        val mark = ordered[i]
        AmenityMapMark(mark.glyph, mark.selected, onTap = { onMark(mark.id) }, numeral = mark.numeral)
    }
}

/**
 * [marks] as two symbol layers on a MapLibre map (places/amenities): each a 24dp surface disc holding its glyph in ink with a small shadow
 * and a hairline edge (so it reads on a dark basemap), drawn from street zoom ([AmenityMark.MIN_ZOOM]) and dropped where it would collide
 * with another, the harder rapid placed first ([AmenityMark.priority] as the sort key); the selected one, ringed in violet, at every zoom
 * and never dropped, and placed first so the others give way to it. A tap on one calls [onMark] with its id.
 */
@Composable
internal fun AmenityMarkLayers(marks: ImmutableList<AmenityMark>, onMark: (String) -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    val violet = MaterialTheme.colorScheme.primary
    val edge = MaterialTheme.colorScheme.outlineVariant
    val vectors = AmenityGlyph.entries.associate { it.name to DiscFace.Glyph(rememberVectorPainter(amenityGlyph(it))) }
    // A graded rapid's disc holds its numeral, measured once per numeral (places/amenities).
    val measurer = rememberTextMeasurer()
    val numerals =
        remember(measurer, ink) {
            (WhitewaterClass.MIN..WhitewaterClass.MAX).mapNotNull(WhitewaterClass::roman).associate { numeral ->
                numeralKey(numeral) to DiscFace.Numeral(measurer.measure(numeral, DiscNumeralStyle.copy(color = ink)))
            }
        }
    val faces = vectors + numerals
    val plain =
        remember(faces, surface, ink, edge) {
            faces.mapValues { (_, face) -> AmenityDiscPainter(face, surface, ink, ring = edge, ringWidth = DISC_EDGE) }
        }
    val chosen =
        remember(faces, surface, ink, violet) {
            faces.mapValues { (_, face) -> AmenityDiscPainter(face, surface, ink, ring = violet, ringWidth = SELECTED_RING) }
        }
    val data = remember(marks) { marksGeoJson(marks) }
    val currentOnMark by rememberUpdatedState(onMark)
    val onClick: FeaturesClickHandler = { features ->
        features.firstNotNullOfOrNull { it.properties?.get(ID)?.jsonPrimitive?.content }?.let(currentOnMark)
        ClickResult.Consume
    }
    val selected = feature[SELECTED].asBoolean()
    // MapLibre Compose can't replace a source's data, so new marks make a new source and layers, in this place in the order.
    key(data) {
        val source = rememberGeoJsonSource(data)
        SymbolLayer(
            id = "amenities",
            source = source,
            minZoom = AmenityMark.MIN_ZOOM.toFloat(),
            filter = !selected,
            // Lowest first: a harder rapid is placed before an easier one or another kind, which give way where they'd collide.
            sortKey = feature[SORT].asNumber(),
            iconImage = byGlyph(plain),
            iconAllowOverlap = const(false),
            onClick = onClick,
        )
        // Above the others, so MapLibre places it first and drops any that would collide with it.
        SymbolLayer(
            id = "amenities-selected",
            source = source,
            filter = selected,
            iconImage = byGlyph(chosen),
            iconAllowOverlap = const(true),
            onClick = onClick,
        )
    }
}

/** Each feature's disc by its `glyph` (a glyph's name, or a rapid's numeral key), from [painters] (one per face). */
private fun byGlyph(painters: Map<String, Painter>): Expression<ImageValue> =
    switch(
        feature[GLYPH],
        painters.map { (face, painter) -> case(face, image(painter, DISC_IMAGE)) },
        fallback = image(painters.getValue(AmenityGlyph.Trailhead.name), DISC_IMAGE),
    )

/** The `glyph` property naming a rapid's numeral disc. */
private fun numeralKey(numeral: String): String = "numeral:$numeral"

/** What a disc holds: a kind's glyph, or a graded rapid's numeral laid out once. */
private sealed interface DiscFace {
    class Glyph(val painter: VectorPainter) : DiscFace

    class Numeral(val layout: TextLayoutResult) : DiscFace
}

/** A rapid's numeral on its disc: bold, small enough for "III" to fit the 24dp disc. */
private val DiscNumeralStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 10.sp)

/** A GeoJSON point per mark, carrying its `id`, its `glyph`'s name, whether it's `selected` and its `sort` key (its priority negated). */
private fun marksGeoJson(marks: List<AmenityMark>): GeoJsonData =
    GeoJsonData.Features(
        FeatureCollection(
            marks.map { mark ->
                Feature(
                    Point(mark.point.toPosition()),
                    buildJsonObject {
                        put(ID, mark.id)
                        put(GLYPH, mark.numeral?.let(::numeralKey) ?: mark.glyph.name)
                        put(SELECTED, mark.selected)
                        put(SORT, -mark.priority)
                    },
                )
            },
        ),
    )

/**
 * Draws an amenity's disc for the map's symbol layer: a soft shadow under a [surface] disc ringed [ringWidth] wide in [ring] (a hairline
 * edge, or the selected one's violet), holding its [face] in [ink] (a glyph, or a rapid's numeral laid out in ink), centred in the image
 * with room for the shadow.
 */
private class AmenityDiscPainter(
    private val face: DiscFace,
    private val surface: Color,
    private val ink: Color,
    private val ring: Color,
    private val ringWidth: Dp,
) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        val radius = AMENITY_DISC.toPx() / 2
        val centre = Offset(size.width / 2, size.height / 2 - SHADOW_DROP.toPx() / 2)
        drawCircle(Color.Black.copy(alpha = SHADOW_ALPHA), radius + SHADOW_SPREAD.toPx(), centre + Offset(0f, SHADOW_DROP.toPx()))
        drawCircle(surface, radius, centre)
        drawCircle(ring, radius - ringWidth.toPx() / 2, centre, style = Stroke(ringWidth.toPx()))
        when (face) {
            is DiscFace.Glyph -> {
                val side = DISC_GLYPH.toPx()
                translate(centre.x - side / 2, centre.y - side / 2) {
                    with(face.painter) { draw(Size(side, side), colorFilter = ColorFilter.tint(ink)) }
                }
            }
            is DiscFace.Numeral -> {
                val text = face.layout.size
                drawText(face.layout, topLeft = Offset(centre.x - text.width / 2f, centre.y - text.height / 2f))
            }
        }
    }
}

private const val ID = "id"
private const val GLYPH = "glyph"
private const val SELECTED = "selected"
private const val SORT = "sort"

/** The row's tile, its corner and its glyph. */
internal val AMENITY_TILE = 26.dp
private val AMENITY_TILE_CORNER = 7.dp
private val AMENITY_TILE_GLYPH = 16.dp

/** The map's disc, its glyph and the selected one's violet ring. */
private val AMENITY_DISC = 24.dp
private val DISC_GLYPH = 15.dp
private val SELECTED_RING = 2.dp

/** The unselected disc's hairline edge, which keeps it off a dark basemap. */
private val DISC_EDGE = 1.dp

/** The disc's small shadow, as the line arrow's mark has. */
private val MARK_SHADOW = 2.dp
private val SHADOW_DROP = 1.dp
private val SHADOW_SPREAD = 0.5.dp
private const val SHADOW_ALPHA = 0.22f

/** The symbol's image: the disc with room round it for its shadow. */
private val DISC_IMAGE = DpSize(28.dp, 28.dp)
