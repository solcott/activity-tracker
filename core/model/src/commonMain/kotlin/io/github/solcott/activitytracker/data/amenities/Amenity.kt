package io.github.solcott.activitytracker.data.amenities

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityView
import io.github.solcott.activitytracker.lexicon.app.MAX_SPAN_E7
import io.github.solcott.activitytracker.lexicon.app.SearchAmenities
import io.github.solcott.activitytracker.lexicon.app.isKnown
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.pointE7
import kotlin.time.Instant

/**
 * An OpenStreetMap amenity beside a place (places/amenities): reference data the AppView serves, with no author and no page. [kind] is one
 * this build knows (`AmenityKind.known`): the repository leaves out any other. Along a path or segment it has [along] (metres from the
 * line's start to its nearest point, in the line's direction) and [off] (metres from the line); near a site, [away] (metres from its
 * centre); in a box, none of them.
 */
@Immutable
data class Amenity(
    /** Its OpenStreetMap element (`n123`, `w456`), unique with its [kind]. */
    val key: String,
    val kind: String,
    val name: String?,
    /** Its position in 1e-7 degrees: a way's or relation's centroid. */
    val latE7: Int,
    val lngE7: Int,
    val details: AmenityDetails,
    /** When the import run that loaded it began, for its source line's month. */
    val importedAt: Instant,
    val along: Int? = null,
    val off: Int? = null,
    val away: Int? = null,
) {
    /** Its position in degrees. */
    val point: GeoPoint
        get() = pointE7(latE7, lngE7)

    /** What keys it in a list or on a map: its element and kind, since one element can be two kinds (a hut with drinking water). */
    val id: String
        get() = "$key:$kind"

    companion object {
        /** [views] as the apps show them: each of a kind this build knows, once by [id]. */
        fun known(views: List<AmenityView>): List<Amenity> = views.mapNotNull(::of).distinctBy { it.id }

        /** [view] as the apps show it, or null for a kind this build doesn't know (places/amenities, "Unknown kind served"). */
        fun of(view: AmenityView): Amenity? =
            view
                .takeIf { AmenityKind.isKnown(it.kind) }
                ?.let {
                    Amenity(
                        key = it.key,
                        kind = it.kind,
                        name = it.name?.takeIf(String::isNotBlank),
                        latE7 = it.lat,
                        lngE7 = it.lng,
                        details = it.details ?: AmenityDetails(),
                        importedAt = it.importedAt,
                        along = it.along,
                        off = it.off,
                        away = it.away,
                    )
                }
    }
}

/**
 * A box to find amenities in, in 1e-7 degrees (places/amenities' "Amenities in an area"). The AppView answers none for a box wider than
 * [MAX_SPAN_E7] on either side, so the apps ask only while [fits].
 */
@Immutable
data class AmenityBox(val minLat: Int, val minLng: Int, val maxLat: Int, val maxLng: Int) {
    /** Whether the AppView answers for this box: neither side wider than 0.05 degrees. */
    val fits: Boolean
        get() = maxLat - minLat <= MAX_SPAN_E7 && maxLng - minLng <= MAX_SPAN_E7

    companion object {
        /** The widest side `feed.searchAmenities` answers, 0.05 degrees. */
        val MAX_SPAN_E7: Int = SearchAmenities.MAX_SPAN_E7
    }
}
