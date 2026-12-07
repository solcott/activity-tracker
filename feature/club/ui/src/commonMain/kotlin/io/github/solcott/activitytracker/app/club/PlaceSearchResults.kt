package io.github.solcott.activitytracker.app.club

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.lexicon.app.PlaceView

/**
 * What a place search found, each place a row that chooses it, then the credit the names need while there are any. When it [marksChosen],
 * the rows are list rows marking [chosen] (a club's home); otherwise plain item rows (a meeting point, which its map then shows).
 */
@Composable
internal fun PlaceSearchResults(fields: PlaceSearchFields, chosen: PlaceView? = null, marksChosen: Boolean = false) {
    fields.places.forEachIndexed { index, place ->
        val choose = { fields.eventSink(PlaceSearchEvent.Choose(index)) }
        if (marksChosen) {
            AppListRow(place.name, onClick = choose, selected = place == chosen, placement = HighlightPlacement.Bleed)
        } else {
            AppItemRow(
                title = { Text(place.name, style = MaterialTheme.typography.bodyLarge) },
                onClick = choose,
                placement = HighlightPlacement.Bleed,
            )
        }
    }
    fields.shownAttribution?.let {
        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
