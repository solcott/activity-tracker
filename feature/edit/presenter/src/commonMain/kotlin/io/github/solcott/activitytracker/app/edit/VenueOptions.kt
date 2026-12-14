package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.record.VenueOption
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.data.sites.NearVenue
import io.github.solcott.activitytracker.lexicon.app.ActivityVenueView
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The strip's lists as options: the track-start suggestion, the athlete's venues, those near the fix and the search's answers. */
internal class VenueOptions(
    val trackStart: VenueOption?,
    val yours: ImmutableList<VenueOption>,
    val near: ImmutableList<VenueOption>,
    val results: ImmutableList<VenueOption>,
) {
    /** Every venue listed, each with no list-specific line, for naming a pick once its list moves on. */
    val all: List<VenueOption>
        get() = yours + near + results + listOfNotNull(trackStart?.copy(trackStart = false))

    companion object {
        fun of(listed: GetActivityVenues.Output?, near: List<NearVenue>, results: List<SiteView>): VenueOptions =
            VenueOptions(
                trackStart = listed?.trackStart?.venueOption(trackStart = true),
                yours = listed?.yours.orEmpty().map { it.venueOption() }.toImmutableList(),
                near = near.map { it.site.venueOption(distance = it.distance) }.toImmutableList(),
                results = results.map { it.venueOption() }.toImmutableList(),
            )
    }
}

/** Keeps [option] under its URI unless a venue is already kept there. */
internal fun MutableMap<String, VenueOption>.keep(option: VenueOption) {
    if (option.uri !in this) put(option.uri, option)
}

/** The venue an activity's visit names, as the strip lists it. */
internal fun SiteViewBasic.venueOption(): VenueOption = VenueOption(uri.value, name, VenueTexts.facilities(venue).toImmutableList())

private fun ActivityVenueView.venueOption(): VenueOption = site.venueOption(sessions = sessions)

internal fun SiteView.venueOption(sessions: Int? = null, distance: Int? = null, trackStart: Boolean = false): VenueOption =
    VenueOption(
        uri = uri.value,
        name = name ?: record.name,
        facilities = VenueTexts.facilities(record.venue).toImmutableList(),
        sessions = sessions,
        distance = distance,
        trackStart = trackStart,
    )
