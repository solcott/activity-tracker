package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapFrame
import io.github.solcott.activitytracker.app.MapInsets
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.SegmentsMap
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.app.browse.MapPlaceMark
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMapButton
import io.github.solcott.activitytracker.app.ui.map.TrailRatingColors
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.map_zoom_in
import io.github.solcott.activitytracker.composeApp.resources.map_zoom_out
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.pointE7
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.stringResource
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expression.Expression
import org.maplibre.compose.expression.dsl.asString
import org.maplibre.compose.expression.dsl.branch
import org.maplibre.compose.expression.dsl.const
import org.maplibre.compose.expression.dsl.eq
import org.maplibre.compose.expression.dsl.feature
import org.maplibre.compose.expression.dsl.match
import org.maplibre.compose.expression.dsl.neq
import org.maplibre.compose.expression.value.ColorValue
import org.maplibre.compose.expression.value.LineCap
import org.maplibre.compose.expression.value.LineJoin
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layer.LineLayer
import org.maplibre.compose.map.MapEvent
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.overlay.MapOverlay
import org.maplibre.compose.source.GeoJsonData
import org.maplibre.compose.source.rememberGeoJsonSource
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.LineString
import org.maplibre.spatialk.geojson.Position

/**
 * Many segments' lines on a map the viewer pans and zooms, north-up (segments/segment-browse): runs in the primary colour, lifts muted and
 * dashed, and the [selected] and [hovered] runs highlighted alike. A tap on a run calls [onSelect] with its URI, and a tap away from every
 * run with null. A mouse pointer over a run calls [onHover] with its URI, and with null once it leaves every run or the map. Each time the
 * camera stops, [onViewport] gets what the map shows. Each new [camera] request moves the map once, framing its box at the map's size when
 * it has one. [hoveredLines], a section of rows under the pointer, are highlighted as [hovered] is. [marker] puts a dot on the map at a
 * place, such as the spot a profile's readout marks along a trail (segments/path-profile), without moving the map. [covered] is how much of
 * the map's edges something drawn over it hides (the Trail page's sheet, Explore's search and panel): a box is framed and a place centred
 * in what's left, and the map's own controls stay clear of it. [onViewport] gets what [area] leaves open, [covered] unless given, again
 * when it changes. [legend] draws the levels' legend in the top-start corner; browse leaves it out, its rows' swatches carrying the level.
 * With [selectionHalo] (browse) a selected or hovered run keeps its own colour on its casing over a wide violet halo, instead of the accent
 * colour. [onRecenter] puts Recenter on the map's trailing edge, labelled [recenterLabel]. [marks] are amenities' discs (places/amenities),
 * drawn from street zoom and the selected one always; a tap on one calls [onMark] with its id instead of selecting a run. Previews and
 * screenshot tests draw the lines on a plain canvas instead, with every mark. [places] are sites' marks (places/explore), each chosen,
 * hovered and highlighted by its URI as a line is.
 */
@Suppress("LambdaParameterEventTrailing") // onHover, optional, comes after the required lambdas and modifier.
@Composable
fun SegmentsMap(
    segments: ImmutableList<MapSegmentLine>,
    selected: String?,
    camera: MapCameraRequest?,
    onViewport: (MapViewport) -> Unit,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    hovered: String? = null,
    onHover: (String?) -> Unit = {},
    hoveredLines: ImmutableSet<String> = persistentSetOf(),
    marker: GeoPoint? = null,
    covered: MapInsets = MapInsets(),
    legend: Boolean = true,
    selectionHalo: Boolean = false,
    onRecenter: (() -> Unit)? = null,
    recenterLabel: String = "",
    marks: ImmutableList<AmenityMark> = persistentListOf(),
    onMark: (String) -> Unit = {},
    places: ImmutableList<MapPlaceMark> = persistentListOf(),
    area: MapInsets = covered,
) {
    // Previews, tests and screenshot tools draw the lines without MapLibre, its native view or a remote style.
    if (LocalInspectionMode.current) {
        BoxWithConstraints(modifier) {
            // What floats over the map's top or side is kept clear, as the live map frames in what's left. A sheet alone is only when a
            // disc is selected, as the live map frames its focus request above it; otherwise the preview keeps fitting the whole box.
            val framed = covered.top > 0 || covered.left > 0 || covered.right > 0 || marks.any { it.selected }
            val insets =
                if (framed && constraints.hasBoundedHeight) covered.within(maxWidth.value.toDouble(), maxHeight.value.toDouble())
                else MapInsets()
            if (insets != MapInsets()) Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceContainer))
            SegmentsPreview(
                segments,
                selected,
                Modifier.matchParentSize().mapInsets(insets),
                hovered,
                hoveredLines,
                marker,
                legend,
                selectionHalo,
                marks,
                onMark,
                places,
                onSelect,
            )
            RecenterButton(onRecenter, recenterLabel, Modifier.align(Alignment.BottomEnd).mapInsets(covered).padding(MapOverlay.Spacing))
        }
        return
    }
    // The legend of the levels the runs are drawn in (segments/trail-ratings), in the top-start corner, clear of the zoom buttons.
    val entries = remember(segments) { SegmentsMap.of(segments, selected = null).legend }
    Box(modifier) {
        SegmentsMapLibre(
            segments,
            selected,
            camera,
            onViewport,
            onSelect,
            hovered,
            onHover,
            hoveredLines,
            marker,
            covered,
            area,
            selectionHalo,
            marks,
            onMark,
            places,
            onRecenter,
            recenterLabel,
            Modifier.matchParentSize(),
        )
        if (legend) RatingLegend(entries, Modifier.align(Alignment.TopStart).padding(MapOverlay.Spacing))
    }
}

/**
 * Recenter, or nothing without [onRecenter]. It goes on the map's bottom trailing corner, clear of the zoom buttons at its top: on the live
 * map stacked above the attribution's button, which it must not cover, and in the corner itself on the preview, which credits no one.
 */
@Composable
private fun RecenterButton(onRecenter: (() -> Unit)?, label: String, modifier: Modifier = Modifier) {
    if (onRecenter == null) return
    AppMapButton(AppIcon.Recenter, label, onRecenter, modifier)
}

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // SegmentsMap's own parameters, and the layers in drawing order.
@Composable
private fun SegmentsMapLibre(
    segments: ImmutableList<MapSegmentLine>,
    selected: String?,
    camera: MapCameraRequest?,
    onViewport: (MapViewport) -> Unit,
    onSelect: (String?) -> Unit,
    hovered: String?,
    onHover: (String?) -> Unit,
    hoveredLines: ImmutableSet<String>,
    marker: GeoPoint?,
    covered: MapInsets,
    area: MapInsets,
    selectionHalo: Boolean,
    marks: ImmutableList<AmenityMark>,
    onMark: (String) -> Unit,
    places: ImmutableList<MapPlaceMark>,
    onRecenter: (() -> Unit)?,
    recenterLabel: String,
    modifier: Modifier = Modifier,
) {
    val runsData = remember(segments) { featuresGeoJson(segments.filterNot { it.lift }) }
    val liftsData = remember(segments) { featuresGeoJson(segments.filter { it.lift }) }
    // The selected and hovered runs: one small source, so a hover rebuilds a layer of a line or two.
    val highlighted = remember(selected, hovered, hoveredLines) { (hoveredLines + listOfNotNull(selected, hovered)).toImmutableSet() }
    val selectedData = remember(segments, highlighted) { featuresGeoJson(segments.filter { !it.lift && it.uri in highlighted }) }
    val downstreamData =
        remember(segments, selected, selectionHalo) {
            featuresGeoJson(segments.filter { it.downstream && (!selectionHalo || it.uri == selected) })
        }
    val ratings = TrailRatingColors.current()
    val plain = MaterialTheme.colorScheme.primary
    val liftColor = MaterialTheme.colorScheme.outline
    val selectedColor = MaterialTheme.colorScheme.tertiary
    val markerRing = MaterialTheme.colorScheme.surface
    // Closed lines' labels (segments/trail-reports), placed on the map's overlay so they follow the camera.
    val closed = remember(segments) { segments.mapNotNull(::closedLabelAt) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnHover by rememberUpdatedState(onHover)
    val currentOnViewport by rememberUpdatedState(onViewport)
    val style = rememberAppMapStyle()
    val mapState =
        rememberMapState(baseStyle = style) {
            LineLayer(id = "segments-lifts", source = rememberGeoJsonSource(liftsData)) {
                color = const(liftColor)
                width = const(2.dp)
                // MapLibre measures dashes in line widths.
                dasharray = const(listOf(LIFT_DASH, LIFT_GAP))
                cap = const(LineCap.Butt)
            }
            val runs = rememberGeoJsonSource(runsData)
            // Each run in its rating level's colour on that level's casing (segments/trail-ratings), by its feature's `level`; a line
            // that isn't a trail (a dive site's outline) is thin and muted, with no casing, until chosen (DESIGN.md "Map lines").
            LineLayer(id = "segments-runs-casing", source = runs) {
                filter = isTrail
                color = byLevel(plainColor = Color.White) { ratings.casing(it) }
                width = const(LINE_WIDTH + CASING_EXTRA)
                cap = const(LineCap.Round)
                join = const(LineJoin.Round)
            }
            LineLayer(id = RUNS_LAYER, source = runs) {
                color = byLevel(plainColor = liftColor) { ratings.line(it) }
                width = match(feature["level"], branch(PLAIN, const(OUTLINE_WIDTH)), fallback = const(LINE_WIDTH))
                cap = const(LineCap.Round)
                join = const(LineJoin.Round)
            }
            // An Extreme run's thin centre line, which makes its black a double line.
            LineLayer(id = "segments-runs-extreme", source = runs) {
                filter = isExtreme
                color = const(TrailRatingColors.EXTREME_CENTRE)
                width = const(LINE_WIDTH / EXTREME_CENTRE_SHARE)
                cap = const(LineCap.Round)
                join = const(LineJoin.Round)
            }
            val chosen = rememberGeoJsonSource(selectedData)
            if (selectionHalo) {
                // Browse: the run's own colour on its casing, over a wide violet halo (DESIGN.md "Map browse").
                LineLayer(id = "segments-selected-halo", source = chosen) {
                    color = const(plain.copy(alpha = SELECTION_HALO_ALPHA))
                    width = const(SELECTION_HALO_WIDTH)
                    cap = const(LineCap.Round)
                    join = const(LineJoin.Round)
                }
                LineLayer(id = "segments-selected-casing", source = chosen) {
                    filter = isTrail
                    color = byLevel(plainColor = Color.White) { ratings.casing(it) }
                    width = const(LINE_WIDTH + CASING_EXTRA)
                    cap = const(LineCap.Round)
                    join = const(LineJoin.Round)
                }
                LineLayer(id = "segments-selected", source = chosen) {
                    color = byLevel(plainColor = plain) { ratings.line(it) }
                    width = const(LINE_WIDTH)
                    cap = const(LineCap.Round)
                    join = const(LineJoin.Round)
                }
                LineLayer(id = "segments-selected-extreme", source = chosen) {
                    filter = isExtreme
                    color = const(TrailRatingColors.EXTREME_CENTRE)
                    width = const(LINE_WIDTH / EXTREME_CENTRE_SHARE)
                    cap = const(LineCap.Round)
                    join = const(LineJoin.Round)
                }
            } else {
                LineLayer(id = "segments-selected", source = chosen) {
                    color = const(selectedColor)
                    width = const(5.dp)
                    cap = const(LineCap.Round)
                    join = const(LineJoin.Round)
                }
            }
            // A section's downstream chevrons from zoom 12 (segments/segment-direction): on browse only along the selected section.
            DownstreamChevronLayer("segments-downstream", downstreamData)
            // The spot a profile's readout marks (segments/path-profile), on top of every line.
            if (marker != null) {
                MarkerLayer("segments-marker", persistentListOf(marker), MARKER_RADIUS, selectedColor, markerRing, MARKER_RING)
            }
            // Amenities' discs over everything (places/amenities).
            AmenityMarkLayers(marks, onMark)
            // Sites' own marks on top, so an amenity gives way to the place it serves (places/explore).
            if (places.isNotEmpty()) PlaceMarkLayers(places, highlighted) { currentOnSelect(it) }
        }
    // Where the map last stopped and the last request it took, kept while its screen is, so a map made again on coming back opens
    // where it was left rather than where it was first sent.
    var applied by rememberSaveable { mutableIntStateOf(NO_REQUEST) }
    var stopped by rememberSaveable(stateSaver = CameraSaver) { mutableStateOf<CameraPosition?>(null) }
    // The map's size in dp, which a request to frame a box fits it to; read here so measuring recomposes and applies a waiting request.
    val density = LocalDensity.current
    var size by remember { mutableStateOf<DpSize?>(null) }
    val measured = size
    // Each request moves the map once, however often it recomposes, once the map is measured: what's drawn over it moves its middle.
    SideEffect(mapState, camera?.id, measured != null) {
        val left = stopped
        when {
            camera != null && camera.id != applied && measured != null -> {
                applied = camera.id
                val frame = camera.frame(measured.width.value.toDouble(), measured.height.value.toDouble(), covered)
                mapState.jumpTo(frame.toCameraUpdate())
            }
            left != null -> mapState.jumpTo(left.toCameraUpdate())
        }
    }
    // What the map shows, once it has a viewport, again when what covers it changes, and then whenever the camera stops.
    LaunchedEffect(mapState, area) {
        if (mapState.isClosed) return@LaunchedEffect
        mapState.awaitViewport()
        val shown = snapshotFlow { size }.filterNotNull()
        mapState.viewportNow(shown.first(), area)?.let(currentOnViewport)
        mapState.events.collect { event ->
            if (event is MapEvent.CameraMoveEnded) {
                stopped = mapState.cameraPosition
                mapState.viewportNow(shown.first(), area)?.let(currentOnViewport)
            }
        }
    }
    val scope = rememberCoroutineScope()
    val interactions =
        remember(mapState) {
            MapInteractions {
                // The run nearest a tap within a finger's width, or none, which clears the choice.
                onUnhandledClick { event ->
                    scope.launch { currentOnSelect(mapState.runAt(event.screenOffset, TAP_SLOP)) }
                    ClickResult.Pass
                }
            }
        }
    // A mouse pointer's latest place over the map, or null once it leaves; one query runs at a time, for the latest place.
    val pointer = remember { Channel<DpOffset?>(Channel.CONFLATED) }
    LaunchedEffect(mapState) { pointer.receiveAsFlow().collectLatest { at -> currentOnHover(at?.let { mapState.runAt(it, HOVER_SLOP) }) } }
    MaplibreMap(
        modifier.onSizeChanged { size = with(density) { it.toSize().toDpSize() } }.pointerInput(Unit) { watchMouse(pointer) },
        state = mapState,
        // North-up, like every other map in the app.
        gestureOptions = NorthUpGestures,
        interactions = interactions,
        overlay = {
            closed.forEach { at -> ClosedMapLabel(Modifier.placedAt(Position(at.lng, at.lat))) }
            segments.forEach { line -> line.lineArrowAt?.let { LineArrowMapMark(Modifier.placedAt(Position(it.lng, it.lat))) } }
            RouteMapOverlay(mapState, insets = covered, aboveAttribution = { RecenterButton(onRecenter, recenterLabel) }) { buttonModifier
                ->
                Column(buttonModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) { ZoomButtons(mapState, size, covered) }
            }
        },
    )
}

/**
 * Sends where a mouse moves over the map, unpressed, to [pointer], and null when it leaves. It watches the Initial pass and consumes
 * nothing, so the map's own gestures see every event as before; a finger or a drag hovers nothing.
 */
private suspend fun PointerInputScope.watchMouse(pointer: Channel<DpOffset?>) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull()?.takeIf { it.type == PointerType.Mouse }
            when {
                change == null -> Unit
                event.type == PointerEventType.Exit -> pointer.trySend(null)
                (event.type == PointerEventType.Enter || event.type == PointerEventType.Move) && !change.pressed ->
                    pointer.trySend(DpOffset(change.position.x.toDp(), change.position.y.toDp()))
            }
        }
    }
}

/**
 * The run whose line passes within [slop] of [at] on screen, or null. A box query, not a wide clear layer to catch taps: MapLibre leaves a
 * fully transparent layer out of its hit testing, and any opacity at all builds into a haze where many segments overlap. None on a closed
 * map.
 */
private suspend fun MapState.runAt(at: DpOffset, slop: Dp): String? {
    if (isClosed) return null
    val box = DpRect(at.x - slop, at.y - slop, at.x + slop, at.y + slop)
    return queryRenderedFeatures(box, setOf(PLACES_CHOSEN_LAYER, PLACES_LAYER, RUNS_LAYER)).firstNotNullOfOrNull {
        it.properties?.get("uri")?.jsonPrimitive?.content
    }
}

/**
 * Zoom in and Zoom out, in a column of map buttons: zoom without gestures, for a mouse without a wheel, a simulator, or anyone who can't
 * pinch. They zoom about the middle of what [covered] leaves of a map of [size].
 */
@Composable
internal fun ZoomButtons(mapState: MapState, size: DpSize? = null, covered: MapInsets = MapInsets()) {
    val scope = rememberCoroutineScope()
    AppMapButton(AppIcon.ZoomIn, stringResource(Res.string.map_zoom_in), onClick = { scope.launch { mapState.zoomBy(1.0, size, covered) } })
    AppMapButton(
        AppIcon.ZoomOut,
        stringResource(Res.string.map_zoom_out),
        onClick = { scope.launch { mapState.zoomBy(-1.0, size, covered) } },
    )
}

/** Zooms the map by [steps] levels, animated, about the middle of what [covered] leaves open of a map of [size], or its own centre. */
internal suspend fun MapState.zoomBy(steps: Double, size: DpSize? = null, covered: MapInsets = MapInsets()) {
    val now = cameraPosition
    val zoom = (now.zoom + steps).coerceIn(MIN_ZOOM, MAX_ZOOM)
    val open = size?.let { viewportNow(it, covered) }
    if (open == null) {
        flyTo(CameraUpdate(center = now.center, zoom = zoom))
        return
    }
    val middle = pointE7(open.centerLat, open.centerLng)
    val insets = covered.within(size.width.value.toDouble(), size.height.value.toDouble())
    flyTo(MapFrame.centring(middle.lat, middle.lng, zoom, insets).toCameraUpdate())
}

/** The box a map of [size] shows between [covered] and that box's centre, in 1e-7 degrees; null while it has no viewport. */
private fun MapState.viewportNow(size: DpSize, covered: MapInsets): MapViewport? {
    if (viewport == null) return null
    val target = cameraPosition
    return MapFrame(target.center.latitude, target.center.longitude, target.zoom)
        .viewport(size.width.value.toDouble(), size.height.value.toDouble(), covered)
}

/**
 * A GeoJSON FeatureCollection of [lines], each a LineString carrying its segment's `uri` and rating `level`; a line whose polyline doesn't
 * decode to two points, which no line string can hold, is left out.
 */
private fun featuresGeoJson(lines: List<MapSegmentLine>): GeoJsonData =
    GeoJsonData.Features(
        FeatureCollection(
            lines.mapNotNull { line ->
                val points = TrackMath.decodePolylineOrNull(line.polyline)?.takeIf { it.size >= 2 } ?: return@mapNotNull null
                val level = if (!line.trail) PLAIN else line.rating?.name ?: UNRATED
                Feature(
                    LineString(points.map { it.toPosition() }),
                    buildJsonObject {
                        put("uri", line.uri)
                        put("level", level)
                    },
                )
            },
        ),
    )

/** Saves a camera position as its centre and zoom, all the browse map changes. */
private val CameraSaver =
    Saver<CameraPosition?, List<Double>>(
        save = { position -> position?.let { listOf(it.center.latitude, it.center.longitude, it.zoom) } },
        restore = { (lat, lng, zoom) -> CameraPosition(center = Position(lng, lat), zoom = zoom) },
    )

private const val NO_REQUEST = -1

private const val MIN_ZOOM = 0.0
private const val MAX_ZOOM = 20.0
private const val LIFT_DASH = 3
private const val LIFT_GAP = 2
private const val RUNS_LAYER = "segments-runs"
private val TAP_SLOP = 12.dp

/** A mouse pointer is precise: a few dp either side of a line hovers it. */
private val HOVER_SLOP = 4.dp

/** A run feature's `level` when nothing rates it. */
private const val UNRATED = "UNRATED"

/** A feature's `level` when it isn't a trail (a dive site's outline): drawn in the accent colour as before ratings. */
private const val PLAIN = "PLAIN"

/** How wide the outline of a place no one chose is drawn, thinner than a run. */
internal val OUTLINE_WIDTH = 2.dp

/** An Extreme run's centre line is this share of its line's width, as [RatingSwatch] draws it. */
private const val EXTREME_CENTRE_SHARE = 3f

/** Whether a feature is a trail run, drawn on a casing, rather than a plain line (a dive site's outline). */
private val isTrail = feature["level"].asString() neq const(PLAIN)

/** Whether a feature is an Extreme run, whose black line has a thin white centre. */
private val isExtreme = feature["level"].asString() eq const(TrailRating.EXTREME.name)

/**
 * A colour per run by its feature's `level`: [color] of each level's index (0 Easiest to 4 Extreme), of null for an unrated run, and
 * [plainColor] for a line that isn't a trail.
 */
private fun byLevel(plainColor: Color, color: (Int?) -> Color): Expression<ColorValue> =
    match(
        feature["level"],
        TrailRating.entries.map { branch(it.name, const(color(it.ordinal))) } + branch(PLAIN, const(plainColor)),
        fallback = const(color(null)),
    )
