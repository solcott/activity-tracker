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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_bike_repair
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_dive_centre
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_hut
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_parking
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_shelter
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_slipway
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_toilets
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_trailhead
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_viewpoint
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_water
import io.github.solcott.activitytracker.composeApp.resources.ic_amenity_waterfall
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
 * An amenity's disc as a map's preview stand-in draws it (places/amenities' "Amenity marks on a place's map"): 24dp in the surface colour
 * with its [glyph] in ink and the small shadow of the cave line arrow's mark, edged by a hairline so it reads on a dark basemap, ringed in
 * violet while [selected]. A tap calls [onTap]. Hidden from screen readers, as the live map's are: the rows carry them.
 */
@Composable
fun AmenityMapMark(glyph: AmenityGlyph, selected: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier) {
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
        Icon(amenityGlyph(glyph), contentDescription = null, Modifier.size(DISC_GLYPH), tint = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * [marks] on a preview canvas fitted to [fitted] with [pad] ([PlacedMarks]), all of them since a preview has no zoom, the selected one last
 * so it draws on top; a tap on one calls [onMark] with its id.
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
    val ordered = remember(marks) { marks.sortedBy { it.selected }.toImmutableList() }
    val points = remember(ordered) { ordered.map { it.point }.toImmutableList() }
    PlacedMarks(points, fitted, pad, modifier) { i ->
        val mark = ordered[i]
        AmenityMapMark(mark.glyph, mark.selected, onTap = { onMark(mark.id) })
    }
}

/**
 * [marks] as two symbol layers on a MapLibre map (places/amenities): each a 24dp surface disc holding its glyph in ink with a small shadow
 * and a hairline edge (so it reads on a dark basemap), drawn from street zoom ([AmenityMark.MIN_ZOOM]) and dropped where it would collide
 * with another; the selected one, ringed in violet, at every zoom and never dropped, and placed first so the others give way to it. A tap
 * on one calls [onMark] with its id.
 */
@Composable
internal fun AmenityMarkLayers(marks: ImmutableList<AmenityMark>, onMark: (String) -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    val violet = MaterialTheme.colorScheme.primary
    val edge = MaterialTheme.colorScheme.outlineVariant
    val vectors = AmenityGlyph.entries.associateWith { rememberVectorPainter(amenityGlyph(it)) }
    val plain =
        remember(vectors, surface, ink, edge) {
            vectors.mapValues { (_, glyph) -> AmenityDiscPainter(glyph, surface, ink, ring = edge, ringWidth = DISC_EDGE) }
        }
    val chosen =
        remember(vectors, surface, ink, violet) {
            vectors.mapValues { (_, glyph) -> AmenityDiscPainter(glyph, surface, ink, ring = violet, ringWidth = SELECTED_RING) }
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
            iconImage = byGlyph(plain),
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

/** Each feature's disc by its `glyph`, from [painters] (one per glyph). */
private fun byGlyph(painters: Map<AmenityGlyph, Painter>): Expression<ImageValue> =
    switch(
        feature[GLYPH],
        painters.map { (glyph, painter) -> case(glyph.name, image(painter, DISC_IMAGE)) },
        fallback = image(painters.getValue(AmenityGlyph.Trailhead), DISC_IMAGE),
    )

/** A GeoJSON point per mark, carrying its `id`, its `glyph`'s name and whether it's `selected`. */
private fun marksGeoJson(marks: List<AmenityMark>): GeoJsonData =
    GeoJsonData.Features(
        FeatureCollection(
            marks.map { mark ->
                Feature(
                    Point(mark.point.toPosition()),
                    buildJsonObject {
                        put(ID, mark.id)
                        put(GLYPH, mark.glyph.name)
                        put(SELECTED, mark.selected)
                    },
                )
            },
        ),
    )

/**
 * Draws an amenity's disc for the map's symbol layer: a soft shadow under a [surface] disc ringed [ringWidth] wide in [ring] (a hairline
 * edge, or the selected one's violet), holding [glyph] in [ink], centred in the image with room for the shadow.
 */
private class AmenityDiscPainter(
    private val glyph: VectorPainter,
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
        val side = DISC_GLYPH.toPx()
        translate(centre.x - side / 2, centre.y - side / 2) { with(glyph) { draw(Size(side, side), colorFilter = ColorFilter.tint(ink)) } }
    }
}

private const val ID = "id"
private const val GLYPH = "glyph"
private const val SELECTED = "selected"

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
