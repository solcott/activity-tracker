package io.github.solcott.activitytracker.app.amenity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.dataresult.dataOrNull
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The amenities of the place [subject] (places/amenities), read each time it or [reloadKey] changes: extra to the page, so null before they
 * answer and when they fail (an older AppView answers `MethodNotImplemented`), and the page shows no card and no error. Retained, so coming
 * back shows them at once.
 */
@Composable
fun rememberPlaceAmenities(amenities: AmenityRepository, subject: AtUri?, reloadKey: Any? = null): ImmutableList<Amenity>? =
    rememberRetainedExtra(subject, reloadKey, enabled = subject != null) {
        subject?.let { amenities.along(it).dataOrNull()?.toImmutableList() }
    }

/** [amenities] as rows for [place] in [units], along a line of [lineMeters]; empty before they load. */
@Composable
fun rememberAmenityRows(
    amenities: ImmutableList<Amenity>?,
    place: AmenityPlace,
    units: UnitSystem,
    lineMeters: Double? = null,
): ImmutableList<AmenityRow> =
    remember(amenities, place, units, lineMeters) {
        amenities?.let { AmenityTexts.rows(it, place, units, lineMeters).toImmutableList() } ?: persistentListOf()
    }

/**
 * What a page keeps of its amenity card (places/amenities): the row [selected], whether every row shows ([expanded]), and, on a map with no
 * camera of its own, where it was last sent ([focus]). A presenter holds one from [rememberAmenityPicks] and publishes its [list].
 */
@Stable
class AmenityPicks {
    var selected by mutableStateOf<String?>(null)
    var expanded by mutableStateOf(false)
    var focus by mutableStateOf<MapCameraRequest?>(null)
        private set

    /**
     * The card over [rows], or null when there are none (no card). A selection sends [onSelected] the row now open (null when closed),
     * where the page clears its own selection and, with [cardFocus] off, frames it with its own camera; with it on, the card's
     * [AmenityList.focus] frames it.
     */
    fun list(
        rows: ImmutableList<AmenityRow>,
        card: AmenityCard,
        cardFocus: Boolean = true,
        onSelected: (AmenityRow?) -> Unit = {},
    ): AmenityList? {
        if (rows.isEmpty()) return null
        val shown = selected?.takeIf { id -> rows.any { it.id == id } }
        return AmenityList(card, rows, shown, expanded, focus.takeIf { cardFocus }) { event -> on(event, rows, cardFocus, onSelected) }
    }

    /** Closes the open row, as selecting something else on the page does. */
    fun clear() {
        selected = null
    }

    private fun on(event: AmenityEvent, rows: List<AmenityRow>, cardFocus: Boolean, onSelected: (AmenityRow?) -> Unit) {
        when (event) {
            AmenityEvent.ShowAll -> expanded = true
            is AmenityEvent.Select -> {
                val index = rows.indexOfFirst { it.id == event.id }
                val row = rows.getOrNull(index)?.takeIf { it.id != selected }
                selected = row?.id
                // A row folded away shows all first (segments/path-page, "Selecting a mark").
                if (index >= AmenityList.FOLD && row != null) expanded = true
                if (row != null && cardFocus) {
                    focus = MapCameraRequest((focus?.id ?: 0) + 1, row.point.lat, row.point.lng, AmenityMark.FOCUS_ZOOM)
                }
                onSelected(row)
            }
        }
    }
}

/** A page's [AmenityPicks], retained with it: a return to the page keeps the open row, and a new visit starts folded with none open. */
@Composable fun rememberAmenityPicks(): AmenityPicks = rememberRetained { AmenityPicks() }
