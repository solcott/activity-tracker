package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.serialization.json.jsonPrimitive
import org.maplibre.compose.expression.Expression
import org.maplibre.compose.expression.dsl.asBoolean
import org.maplibre.compose.expression.dsl.asNumber
import org.maplibre.compose.expression.dsl.const
import org.maplibre.compose.expression.dsl.feature
import org.maplibre.compose.expression.dsl.not
import org.maplibre.compose.expression.value.ImageValue
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.FeatureClickHandler
import org.maplibre.compose.layer.SymbolLayer
import org.maplibre.compose.source.GeoJsonData
import org.maplibre.compose.source.rememberGeoJsonSource

/**
 * How a [ChosenSymbolLayers] draws its points: its two layers' ids, and the properties holding each point's id, whether it's chosen and,
 * when some come before others, the number they are placed by ([sortKey]), lowest first.
 */
internal class ChosenSymbols(
    val layer: String,
    val chosenLayer: String,
    val id: String,
    val chosen: String,
    val sortKey: String? = null,
)

/**
 * [data]'s points as two symbol layers on a MapLibre map: each its [image], from [minZoom] on and dropped where it would collide with
 * another; the chosen ones the [image] for those, at every zoom, never dropped. A tap on one calls [onSelect] with its id.
 */
@Composable
internal fun ChosenSymbolLayers(
    data: GeoJsonData,
    symbols: ChosenSymbols,
    image: (chosen: Boolean) -> Expression<ImageValue>,
    minZoom: Float = 0f,
    onSelect: (String) -> Unit,
) {
    val currentOnSelect by rememberUpdatedState(onSelect)
    val onClick = FeatureClickHandler { event ->
        event.hits.firstNotNullOfOrNull { it.feature.properties?.get(symbols.id)?.jsonPrimitive?.content }?.let(currentOnSelect)
        ClickResult.Consume
    }
    val source = rememberGeoJsonSource(data)
    val isChosen = feature[symbols.chosen].asBoolean()
    SymbolLayer(id = symbols.layer, source = source) {
        this.minZoom = minZoom
        filter = !isChosen
        if (symbols.sortKey != null) sortKey = feature[symbols.sortKey].asNumber()
        iconImage = image(false)
        iconAllowOverlap = const(false)
        interactions { onClick(handler = onClick) }
    }
    // Above the others, so MapLibre places it first and drops any that would collide with it.
    SymbolLayer(id = symbols.chosenLayer, source = source) {
        filter = isChosen
        iconImage = image(true)
        iconAllowOverlap = const(true)
        interactions { onClick(handler = onClick) }
    }
}
