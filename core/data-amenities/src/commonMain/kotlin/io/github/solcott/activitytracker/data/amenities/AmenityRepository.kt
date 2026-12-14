package io.github.solcott.activitytracker.data.amenities

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.AmenityView
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.SearchAmenities
import io.github.solcott.dataresult.Outcome

/**
 * The AppView's amenity queries (places/amenities): OpenStreetMap reference data beside a place, read only. A kind this build doesn't know
 * is left out ([Amenity.of]). Every read is extra to its page: an AppView without the queries (`MethodNotImplemented`) or any other failure
 * is an [Outcome.Error], and the page shows no card.
 */
@SingleIn(SessionScope::class)
@Inject
class AmenityRepository(private val clients: SessionClients) {
    /**
     * The amenities of the place [subject] (a path, segment or site): along a line, ordered along it with `along` and `off`; near a site,
     * nearest first with `away`.
     */
    suspend fun along(subject: AtUri): Outcome<List<Amenity>> = outcomeOf {
        clients.appView.query(GetPlaceAmenities.method, GetPlaceAmenities.Params(subject)).amenities.known()
    }

    /**
     * The amenities of [kinds] (`AmenityKind` values; every known kind when empty) in [box]. A box the AppView won't answer for
     * ([AmenityBox.fits]) answers none without asking.
     */
    suspend fun inBox(box: AmenityBox, kinds: List<String>): Outcome<List<Amenity>> = outcomeOf {
        if (!box.fits) {
            emptyList()
        } else {
            val params =
                SearchAmenities.Params(
                    box.minLat,
                    minLng = box.minLng,
                    maxLat = box.maxLat,
                    maxLng = box.maxLng,
                    kinds = kinds.ifEmpty { null },
                )
            val output = clients.appView.query(SearchAmenities.method, params)
            if (output.tooWide == true) emptyList() else output.amenities.known()
        }
    }

    /** These views as the apps show them: unknown kinds left out, and an element served twice (two regions' imports) kept once. */
    private fun List<AmenityView>.known(): List<Amenity> = mapNotNull(Amenity::of).distinctBy { it.id }
}
