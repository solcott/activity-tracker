package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityView
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.SearchAmenities
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred

/**
 * What a test's fake AppView answers for amenities (places/amenities): `getPlaceAmenities` with [along] (null answers 501, an AppView
 * without the query) once [gate] completes, and `searchAmenities` with [inBox], recording each box asked for in [boxes].
 */
class TestAmenities {
    @Volatile var along: List<AmenityView>? = emptyList()
    @Volatile var inBox: List<AmenityView> = emptyList()
    @Volatile var gate: CompletableDeferred<Unit>? = null
    val boxes: MutableList<String> = java.util.concurrent.CopyOnWriteArrayList()

    /** Completes once `getPlaceAmenities` has been answered. */
    val answered: CompletableDeferred<Unit> = CompletableDeferred()

    /** `getPlaceAmenities`' body, or null for 501. */
    suspend fun placeBody(): String? {
        gate?.await()
        return along
            ?.let { AtJson.encodeToString(GetPlaceAmenities.Output.serializer(), GetPlaceAmenities.Output(it)) }
            .also { answered.complete(Unit) }
    }

    /** `searchAmenities`' body for the request's [query]. */
    fun boxBody(query: String): String {
        boxes += query
        return AtJson.encodeToString(SearchAmenities.Output.serializer(), SearchAmenities.Output(inBox))
    }

    companion object {
        /** When a test's amenities were imported. */
        val IMPORTED: Instant = Instant.parse("2026-12-03T00:00:00Z")

        /** One amenity as the AppView serves it, at [lat], [lng] in degrees. */
        @Suppress("LongParameterList") // Every field a test sets.
        fun view(
            key: String,
            kind: String,
            lat: Double = LAT,
            lng: Double = LNG,
            name: String? = null,
            details: AmenityDetails? = null,
            along: Int? = null,
            off: Int? = null,
            away: Int? = null,
        ): AmenityView =
            AmenityView(
                key,
                kind = kind,
                lat = (lat * E7).toInt(),
                lng = (lng * E7).toInt(),
                importedAt = IMPORTED,
                name = name,
                details = details,
                along = along,
                off = off,
                away = away,
            )

        /** Burlington, Vermont: where an amenity lies unless a test places it. */
        private const val LAT = 44.48
        private const val LNG = -73.21

        /** Degrees to E7. */
        private const val E7 = 1e7
    }
}
