package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.visibility.AudienceIcon
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The activity form's Venue strip (sites/venues): the venue the athlete picked ([chosen], null for none), the venue the activity's track
 * starts in ([trackStart], a suggestion only), the athlete's own venues fitting the sport ([yours], most sessions first), the Nearby row
 * ([nearby]) with what it found ([near], nearest first), and a search by name ([query], answered in [results]). [noun] names the sport's
 * venues in the Nearby row's lines ([VenueNoun]). Picks and the location ask go to [eventSink], which the strip's holder fills.
 *
 * The location fix behind [near] stays in the holder, rounded, and is dropped when the strip closes ([VenueEvent.Closed]); this field
 * carries only each venue's distance from it.
 */
@Immutable
data class VenueField(
    val chosen: VenueOption? = null,
    val trackStart: VenueOption? = null,
    val yours: ImmutableList<VenueOption> = persistentListOf(),
    val nearby: VenueNearby = VenueNearby.Unavailable,
    val near: ImmutableList<VenueOption> = persistentListOf(),
    val noun: VenueNoun = VenueNoun.Pools,
    /** The athlete's venues are still loading. */
    val loading: Boolean = false,
    /** The athlete's segment matching is off, so a pick gives no visit until it's on. */
    val matchingOff: Boolean = false,
    /** The platform's location permission is to be asked for now: the UI asks, then sends [VenueEvent.PermissionResult]. */
    val askPermission: Boolean = false,
    val query: TextFieldState = textFieldStateOf(""),
    val results: ImmutableList<VenueOption> = persistentListOf(),
    /** The search has a query and found nothing. */
    val noResults: Boolean = false,
    /** Who sees the venue: Map's audience (a `Visibility`), which the strip's row shows as every detail row does; null while unknown. */
    val audience: String? = null,
    val eventSink: (VenueEvent) -> Unit = {},
) {
    /** Whether [option] is the venue the activity is at as edited. */
    fun isChosen(option: VenueOption): Boolean = option.uri == chosen?.uri

    /** Whether None is chosen. */
    val noneChosen: Boolean
        get() = chosen == null

    /** Whether the strip shows the Nearby row at all: the platform has a location (never on the web). */
    val offersNearby: Boolean
        get() = nearby != VenueNearby.Unavailable

    /** Whether the Nearby row offers Use my location: not yet asked, or found and closed since. */
    val offersAsk: Boolean
        get() = nearby == VenueNearby.Offer
}

/** Where the Venue strip's Nearby row is. */
enum class VenueNearby {
    /** The platform has no location (the web): no row. */
    Unavailable,

    /** "Find pools near you" with Use my location, nothing asked yet. */
    Offer,

    /** One fix asked for and the venues near it read: "Finding pools near you…". */
    Finding,

    /** The venues near the fix are listed ([VenueField.near]) under "Near you". */
    Found,

    /** Refused or no fix: "Location is off. Search by name below.", never asked again while the editor is open. */
    Off,

    /** No venue in the box around the fix: "No pools mapped near you. Search by name below." */
    NoneNearby,
}

/** How the Nearby row names the sport's venues: pools, climbing gyms, rinks or tracks (sites/venues). */
enum class VenueNoun(val key: String) {
    Pools("pools"),
    ClimbingGyms("gyms"),
    Rinks("rinks"),
    Tracks("tracks");

    companion object {
        /** The noun of the venues holding [facilities], by the first of them. */
        fun of(facilities: List<String>): VenueNoun =
            when (facilities.firstOrNull()) {
                VenueFacility.CLIMBING,
                VenueFacility.BOULDERING -> ClimbingGyms
                VenueFacility.ICE_RINK -> Rinks
                VenueFacility.INDOOR_TRACK -> Tracks
                else -> Pools
            }
    }
}

/**
 * One venue the strip offers: its [uri], [name] and known [facilities]; the athlete's [sessions] there for one of their venues; its
 * [distance] in whole metres from the fix for one near them; and whether it's where the track starts ([trackStart]).
 */
@Immutable
data class VenueOption(
    val uri: String,
    val name: String,
    val facilities: ImmutableList<String> = persistentListOf(),
    val sessions: Int? = null,
    val distance: Int? = null,
    val trackStart: Boolean = false,
    /** Its pool's length in centimeters, the longest when it has several; null when it lists none. */
    val poolLength: Int? = null,
)

sealed interface VenueEvent {
    /** Picks the venue at [uri], or None for null. */
    data class Pick(val uri: String?) : VenueEvent

    /** Use my location: asks for one fix, the platform's permission first when it hasn't been asked. */
    data object UseLocation : VenueEvent

    /** The answer to the permission [VenueField.askPermission] asked for. */
    data class PermissionResult(val granted: Boolean) : VenueEvent

    /** The strip closed: the fix and the venues near it are dropped. */
    data object Closed : VenueEvent
}

/** What the Venue strip says (sites/venues), for the shared and the native strip. */
@Suppress("TooManyFunctions") // One per line of the strip: its summary, audience, rows, the Nearby row's states, search and the pick.
object VenueStripTexts {
    val title: AppText = AppText.named("venue_strip_title")
    val none: AppText = AppText.named("venue_strip_none")
    val search: AppText = AppText.named("venue_strip_search")
    val searchHint: AppText = AppText.named("venue_strip_search_hint")
    val yoursTitle: AppText = AppText.named("venue_strip_yours")
    val nearTitle: AppText = AppText.named("venue_strip_near")
    val noResults: AppText = AppText.named("venue_strip_no_results")
    val useLocation: AppText = AppText.named("venue_strip_use_location")
    val askLine: AppText = AppText.named("venue_strip_ask_line")
    val off: AppText = AppText.named("venue_strip_off")
    val offLine: AppText = AppText.named("venue_strip_off_line")
    val matchingOff: AppText = AppText.named("venue_strip_matching_off")

    /**
     * The closed strip's line: "Northwest Aquatics · your pick", adding "Counts with matching on" with matching off; or "None". The note is
     * kept short so the whole line fits the two lines both UIs give a strip's summary.
     */
    fun summary(field: VenueField): AppText {
        val chosen = field.chosen ?: return AppText.named("venue_strip_none_chosen")
        val picked = AppText.named("venue_strip_chosen", AppText.written(chosen.name))
        return if (field.matchingOff) AppText.dotted(picked, matchingOff) else picked
    }

    /** The row's audience mark ("Followers"), Map's audience; null while unknown. */
    fun audience(field: VenueField): AppText? = field.audience?.let(VisibilityTexts::mark)

    /** What a screen reader says for [audience] ("Visible to: Followers"). */
    fun audienceDescription(field: VenueField): AppText? = field.audience?.let(VisibilityTexts::markDescription)

    /** The icon beside [audience]. */
    fun audienceIcon(field: VenueField): AudienceIcon? = field.audience?.let(VisibilityTexts::markIcon)

    /** The Nearby row's title: "Find pools near you", or while finding "Finding pools near you…". */
    fun nearbyTitle(field: VenueField): AppText =
        when (field.nearby) {
            VenueNearby.Finding -> AppText.named("venue_strip_finding_${field.noun.key}")
            VenueNearby.Off -> off
            VenueNearby.NoneNearby -> AppText.named("venue_strip_none_near_${field.noun.key}")
            else -> AppText.named("venue_strip_find_${field.noun.key}")
        }

    /** The Nearby row's line under its title: what the ask does, or after a refusal where to turn it on; none otherwise. */
    fun nearbyLine(field: VenueField): AppText? =
        when (field.nearby) {
            VenueNearby.Offer -> askLine
            VenueNearby.Off -> offLine
            else -> null
        }

    /** The key the strip's None choice is listed under. */
    const val NONE_KEY: String = "none"

    /** The key of the strip's choice: the chosen venue's URI, or [NONE_KEY]. */
    fun selected(field: VenueField): String = field.chosen?.uri ?: NONE_KEY

    /** The track-start suggestion and the athlete's venues as choices, the suggestion first. */
    fun yours(field: VenueField, units: UnitSystem): List<ChoiceOption> =
        (listOfNotNull(field.trackStart) + field.yours.filter { it.uri != field.trackStart?.uri }).map { choice(it, units) }

    /** The venues near the fix as choices, nearest first. */
    fun near(field: VenueField, units: UnitSystem): List<ChoiceOption> = field.near.map { choice(it, units) }

    /** None, as a choice. */
    val noneChoice: ChoiceOption
        get() = ChoiceOption(NONE_KEY, none)

    /** The search's answers as choices. */
    fun results(field: VenueField, units: UnitSystem): List<ChoiceOption> = field.results.map { choice(it, units) }

    /** The pick a choice's [key] sends: its venue, or None for [NONE_KEY]. */
    fun pick(key: String): VenueEvent = VenueEvent.Pick(key.takeIf { it != NONE_KEY })

    private fun choice(option: VenueOption, units: UnitSystem): ChoiceOption =
        ChoiceOption(option.uri, AppText.written(option.name), line(option, units))

    /**
     * An option's line: "Your track starts here" for the track's suggestion; else its facilities ("Pool · Ice rink") with the athlete's
     * sessions there ("Pool · 14 sessions") or its distance from the fix ("Pool · 0.6 mi").
     */
    fun line(option: VenueOption, units: UnitSystem): AppText {
        if (option.trackStart) return AppText.named("venue_strip_track_start")
        val words = option.facilities.mapNotNull(VenueTexts::facility)
        val extra =
            option.sessions?.let { AppText.count("venue_strip_sessions", it) }
                ?: option.distance?.let { StatText.distance(it.toDouble(), units) }
        return AppText.dotted(words + listOfNotNull(extra)) ?: VenueTexts.kicker
    }

    /** The glyph of an option's swatch: its lead facility's. */
    fun glyph(option: VenueOption): VenueGlyph = VenueTexts.glyph(option.facilities.firstOrNull())
}
