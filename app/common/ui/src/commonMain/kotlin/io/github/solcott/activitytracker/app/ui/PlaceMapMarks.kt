package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.MapPlaceMark
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.line_arrow
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.vectorResource
import org.maplibre.compose.expression.Expression
import org.maplibre.compose.expression.dsl.asBoolean
import org.maplibre.compose.expression.dsl.branch
import org.maplibre.compose.expression.dsl.const
import org.maplibre.compose.expression.dsl.feature
import org.maplibre.compose.expression.dsl.image
import org.maplibre.compose.expression.dsl.match
import org.maplibre.compose.expression.dsl.not
import org.maplibre.compose.expression.value.ImageValue
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.FeatureClickHandler
import org.maplibre.compose.layer.SymbolLayer
import org.maplibre.compose.source.GeoJsonData
import org.maplibre.compose.source.rememberGeoJsonSource
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point

// Sites' marks on a map (places/explore, DESIGN.md "Map browse"): the mark a site's row leads with, at its centre.

/**
 * [places] as two symbol layers on a MapLibre map: each its row's mark on the surface colour, dropped where it would collide with another;
 * those of [highlighted] (the chosen one and one under the pointer) ringed in violet and never dropped. A tap calls [onSelect] with the
 * place's URI. The layers' features carry `uri`, as the lines' do, so a pointer over one finds its place.
 */
@Composable
internal fun PlaceMarkLayers(places: ImmutableList<MapPlaceMark>, highlighted: ImmutableSet<String>, onSelect: (String) -> Unit) {
    val kinds = remember(places) { places.map { it.mark }.distinct() }
    val plain = kinds.associate { it.toString() to placeMarkPainter(it, chosen = false) }
    val chosen = kinds.associate { it.toString() to placeMarkPainter(it, chosen = true) }
    val data = remember(places, highlighted) { placesGeoJson(places, highlighted) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val onClick = FeatureClickHandler { event ->
        event.hits.firstNotNullOfOrNull { it.feature.properties?.get(URI)?.jsonPrimitive?.content }?.let(currentOnSelect)
        ClickResult.Consume
    }
    val source = rememberGeoJsonSource(data)
    val isChosen = feature[CHOSEN].asBoolean()
    SymbolLayer(id = PLACES_LAYER, source = source) {
        filter = !isChosen
        iconImage = byMark(plain)
        iconAllowOverlap = const(false)
        interactions { onClick(handler = onClick) }
    }
    // Above the others, so MapLibre places it first and drops any that would collide with it.
    SymbolLayer(id = PLACES_CHOSEN_LAYER, source = source) {
        filter = isChosen
        iconImage = byMark(chosen)
        iconAllowOverlap = const(true)
        interactions { onClick(handler = onClick) }
    }
}

private fun byMark(painters: Map<String, Painter>): Expression<ImageValue> =
    match(
        feature[MARK],
        painters.map { (mark, painter) -> branch(mark, image(painter, size = DpSize(IMAGE, IMAGE))) },
        fallback = image(painters.values.first(), size = DpSize(IMAGE, IMAGE)),
    )

private fun placesGeoJson(places: List<MapPlaceMark>, highlighted: ImmutableSet<String>): GeoJsonData =
    GeoJsonData.Features(
        FeatureCollection(
            places.map { place ->
                Feature(
                    Point(place.point.toPosition()),
                    buildJsonObject {
                        put(URI, place.uri)
                        put(MARK, place.mark.toString())
                        put(CHOSEN, place.uri in highlighted)
                    },
                )
            },
        ),
    )

/**
 * [places] on a preview canvas fitted to [fitted] with [pad] ([PlacedMarks]), as the map draws them: one whose centre falls within a mark's
 * width of another drops out, never one of [highlighted]. A tap calls [onSelect]. Hidden from screen readers, as the live map's are: the
 * rows carry them.
 */
@Composable
internal fun PreviewPlaceMarks(
    places: ImmutableList<MapPlaceMark>,
    highlighted: ImmutableSet<String>,
    fitted: ImmutableList<GeoPoint>,
    pad: Dp,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (places.isEmpty()) return
    val ordered = remember(places, highlighted) { places.sortedByDescending { it.uri in highlighted } }
    val points = remember(ordered) { ordered.map { it.point }.toImmutableList() }
    PlacedMarks(points, fitted, pad, modifier, apart = PLATE) { i ->
        val place = ordered[i]
        Image(
            placeMarkPainter(place.mark, chosen = place.uri in highlighted),
            contentDescription = null,
            Modifier.testTag(TestTags.PLACE_MAP_MARK)
                .semantics { hideFromAccessibility() }
                .size(IMAGE)
                .clickable(role = Role.Button) { onSelect(place.uri) },
        )
    }
}

/** [mark] as a map draws it, ringed in violet when [chosen]. */
@Composable
private fun placeMarkPainter(mark: BrowseMark, chosen: Boolean): Painter =
    key(mark) {
        val violet = MaterialTheme.colorScheme.primary
        val surface = MaterialTheme.colorScheme.surface
        val face =
            when (mark) {
                is BrowseMark.Summit ->
                    MarkFace(PlaceSignColors.Summit.panel, PlaceSignColors.Summit.ink, peak = if (mark.pass) Peak.Saddle else Peak.Summit)
                is BrowseMark.Crag ->
                    MarkFace(PlaceSignColors.Crag.panel, PlaceSignColors.Crag.ink, painterOf(cragGlyph(CragTexts.glyph(mark.boulder))))
                is BrowseMark.Water -> MarkFace(PlaceSignColors.Water.panel, PlaceSignColors.Water.ink, painterOf(spotGlyph(mark.glyph)))
                is BrowseMark.Venue -> MarkFace(PlaceSignColors.Venue.panel, PlaceSignColors.Venue.ink, painterOf(venueGlyph(mark.glyph)))
                // A dive site's ring; no other mark is a site's.
                else ->
                    MarkFace(
                        panel = null,
                        ink = violet,
                        glyph =
                            if ((mark as? BrowseMark.Site)?.overhead == true) painterOf(vectorResource(Res.drawable.line_arrow)) else null,
                    )
            }
        remember(face, surface, violet, chosen) { PlaceMarkPainter(face, surface, violet.takeIf { chosen }) }
    }

@Composable private fun painterOf(glyph: ImageVector): VectorPainter = rememberVectorPainter(glyph)

/** A summit's drawn glyph or a pass's. */
private enum class Peak {
    Summit,
    Saddle,
}

/** What a mark holds: a swatch in [panel] with its glyph in [ink], or with no panel a ring in [ink]. */
private data class MarkFace(val panel: Color?, val ink: Color, val glyph: VectorPainter? = null, val peak: Peak? = null)

/**
 * Draws a site's mark for the map: a soft shadow, a plate in the [surface] colour so it reads on any tiles, then the [face]'s swatch and
 * glyph or its ring, and with [ring] the chosen one's outline round it all.
 */
private class PlaceMarkPainter(private val face: MarkFace, private val surface: Color, private val ring: Color?) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        plate(PLATE, Color.Black.copy(alpha = SHADOW_ALPHA), drop = SHADOW_DROP)
        plate(PLATE, surface)
        if (face.panel != null) plate(SWATCH, face.panel) else plate(SWATCH - DIVE_RING, face.ink, style = Stroke(DIVE_RING.toPx()))
        if (ring != null) plate(PLATE + CHOSEN_RING, ring, style = Stroke(CHOSEN_RING.toPx()))
        face.glyph?.let { glyph ->
            val side = (if (face.panel == null) ARROW else GLYPH).toPx()
            inset((size.width - side) / 2, (size.height - side) / 2) {
                with(glyph) { draw(Size(side, side), colorFilter = ColorFilter.tint(face.ink)) }
            }
        }
        face.peak?.let { peak ->
            val high = PEAK.toPx()
            inset((size.width - high * GLYPH_ASPECT) / 2, (size.height - high) / 2) {
                if (peak == Peak.Saddle) saddle(face.ink) else peak(face.ink)
            }
        }
    }

    /** The mark's shape, [side] across, centred: a disc for a dive site's ring, else a rounded square. */
    private fun DrawScope.plate(side: Dp, color: Color, drop: Dp = 0.dp, style: DrawStyle = Fill) {
        val across = side.toPx()
        val corner = if (face.panel == null) across / 2 else across * CORNER_SHARE
        drawRoundRect(
            color,
            Offset((size.width - across) / 2, (size.height - across) / 2 + drop.toPx()),
            Size(across, across),
            CornerRadius(corner),
            style = style,
        )
    }
}

internal const val PLACES_LAYER = "places"
internal const val PLACES_CHOSEN_LAYER = "places-chosen"
private const val URI = "uri"
private const val MARK = "mark"
private const val CHOSEN = "chosen"

/** The swatch, as a row's is a little larger to be found on a map, and the surface plate round it. */
private val SWATCH = 26.dp
private val PLATE = 29.dp
private val GLYPH = 17.dp
private val ARROW = 16.dp
private val PEAK = 11.dp
private val DIVE_RING = 3.dp
private val CHOSEN_RING = 3.dp
private const val CORNER_SHARE = 5f / 22f
private val SHADOW_DROP = 1.dp
private const val SHADOW_ALPHA = 0.22f

/** The image: the plate with room for the chosen ring and the shadow. */
private val IMAGE = 38.dp
