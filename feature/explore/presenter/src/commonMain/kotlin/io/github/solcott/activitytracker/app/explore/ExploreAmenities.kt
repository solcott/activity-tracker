package io.github.solcott.activitytracker.app.explore

import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The amenity kinds Explore draws at street zoom (places/amenities). */
internal object ExploreAmenities {
    private val everything: ImmutableList<String> = AmenityKind.all.toImmutableList()

    /** Dive sites: dive centres and slipways. */
    val diveSites: ImmutableList<String> = persistentListOf(AmenityKind.DIVE_CENTRE, AmenityKind.SLIPWAY)

    /** The river's kinds: put-ins, take-outs, shared ones, portages and rapids (segments/whitewater-sections). */
    val river: Set<String> =
        setOf(AmenityKind.PUT_IN, AmenityKind.EGRESS, AmenityKind.PUT_IN_EGRESS, AmenityKind.PORTAGE, AmenityKind.RAPID)

    /** Trails & roads: every kind but [diveSites]'. */
    val trails: ImmutableList<String> = (AmenityKind.all - diveSites.toSet()).toImmutableList()

    private val land: ImmutableList<String> = (trails - river).toImmutableList()

    /** The kinds for [kind] (null for All) and, under trails, the sport [groups] browsed (null for every one). */
    fun of(kind: ExploreKind?, groups: List<String>?): ImmutableList<String> =
        when (kind) {
            null -> everything
            ExploreKind.DIVE_SITES -> diveSites
            ExploreKind.TRAILS -> if (groups == null || SegmentSportGroup.PADDLE in groups) trails else land
            ExploreKind.CRAGS,
            ExploreKind.SUMMITS,
            ExploreKind.WATER,
            ExploreKind.VENUES -> land
        }
}
