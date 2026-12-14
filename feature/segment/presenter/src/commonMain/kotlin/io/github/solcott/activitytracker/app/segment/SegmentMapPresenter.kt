package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.rememberAmenityPicks
import io.github.solcott.activitytracker.app.amenity.rememberAmenityRows
import io.github.solcott.activitytracker.app.amenity.rememberPlaceAmenities
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.uistate.circuit.produceRetainedContentState

@CircuitInject(SegmentMapScreen::class, SessionScope::class)
@Composable
fun SegmentMapPresenter(
    screen: SegmentMapScreen,
    navigator: Navigator,
    segments: SegmentRepository,
    units: UnitsRepository,
    amenities: AmenityRepository,
): SegmentMapState {
    val uri = AtUri(screen.uri)
    val reload = rememberReload()
    // Retained, so coming back shows the map at once; a retry reloads under it.
    val loaded = produceRetainedContentState<SegmentView?>(null, uri, reload.key) { segments.segmentOutcome(uri) }
    val segment = loaded.data
    // As the segment screen draws and credits it.
    val content =
        remember(segment) { segment?.let { SegmentMapContent(mapLine(it.record.line), it.currentName, creditOf(it.record), segment = it) } }
    // The segment's amenities (places/amenities), extra to the map: a tapped one shows in its card until the map is tapped elsewhere.
    val unitSystem by units.units.collectAsState()
    val found = rememberPlaceAmenities(amenities, uri, reload.key)
    val rows = rememberAmenityRows(found, AmenityPlace.Segment, unitSystem, segment?.distanceMeters?.toDouble())
    val amenityList = rememberAmenityPicks().list(rows, AmenityCard.AlongTheWay, cardFocus = false)
    return SegmentMapState(content = loaded.mapContent { _ -> content }, amenities = amenityList) { event ->
        when (event) {
            SegmentMapEvent.Back -> navigator.pop()
            SegmentMapEvent.Retry -> reload.retry()
        }
    }
}
