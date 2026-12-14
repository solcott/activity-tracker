package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.admits
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf

/**
 * The glyphs of an indoor venue (sites/venues, DESIGN.md "Place sign"): the [Roof] on every venue sign's tile, and per facility a climbing
 * [Hold], a [Pool]'s waves, a [Skate] for a rink and a [Track]'s oval, on its chips and its row's swatch. [drawable] names its image in
 * both UIs' resources.
 */
enum class VenueGlyph(val drawable: String) {
    Roof("ic_venue_roof"),
    Hold("ic_venue_hold"),
    Pool("ic_venue_pool"),
    Skate("ic_venue_skate"),
    Track("ic_venue_track"),
}

/** A facility chip under a venue sign's name (sites/venues): its [glyph] and [word] ("Pool 50 m"), in the tile's colours. */
@Immutable data class SignChip(val glyph: VenueGlyph, val word: AppText)

/**
 * What the apps say about an indoor venue (sites/venues, dev/shared-display-text): its kicker and tile, each facility's glyph and word, its
 * chips, its row's glyph and line, and the facility a sport is done on there. Every client (the sign, rows, the Venue card and strip, the
 * story and feed card) reads these.
 */
object VenueTexts {
    /** The sign's kicker and a venue's kind: "Indoor venue". */
    val kicker: AppText = AppText.named("venue_site_kind")

    /** The word under the roof on the sign's tile: "Venue". */
    val tileWord: AppText = AppText.named("venue_tile")

    /** [facility]'s glyph: the hold for climbing walls or bouldering, waves for a pool, a skate for a rink, the oval for a track. */
    fun glyph(facility: String?): VenueGlyph =
        when (facility) {
            VenueFacility.CLIMBING,
            VenueFacility.BOULDERING -> VenueGlyph.Hold
            VenueFacility.POOL -> VenueGlyph.Pool
            VenueFacility.ICE_RINK -> VenueGlyph.Skate
            VenueFacility.INDOOR_TRACK -> VenueGlyph.Track
            else -> VenueGlyph.Roof
        }

    /** [facility]'s word ("Climbing walls", "Bouldering", "Pool", "Ice rink", "Indoor track"); null for one this app doesn't know. */
    fun facility(facility: String): AppText? = facility.takeIf { it in VenueFacility.all }?.let { AppText.named("venue_facility_$it") }

    /** [venue]'s known facilities, in the record's order, each once. */
    fun facilities(venue: SiteVenue?): List<String> = venue?.facilities.orEmpty().filter { it in VenueFacility.all }.distinct()

    /** The lead facility's glyph, a venue's row swatch and card swatch: its first known facility's, or the roof with none. */
    fun leadGlyph(venue: SiteVenue?): VenueGlyph = glyph(facilities(venue).firstOrNull())

    /** A place row's line, the Venue card's too: the facilities' words, dotted ("Pool · Ice rink"), or "Indoor venue" with none known. */
    fun rowLine(venue: SiteVenue?): AppText = AppText.dotted(facilities(venue).mapNotNull(::facility)) ?: kicker

    /** [facility]'s chip word: its word, or for a pool with a length "Pool 50 m", or "Pool 25 yd" when the length is whole yards. */
    fun chipWord(facility: String, venue: SiteVenue?): AppText? {
        val length = venue?.poolLength?.takeIf { facility == VenueFacility.POOL }
        return facility(facility)?.let { word -> length?.let(::poolLength) ?: word }
    }

    /** "Pool 25 yd" for a length within 1 cm of whole yards, else "Pool 50 m" in whole metres. */
    fun poolLength(centimetres: Int): AppText {
        val yards = (centimetres / CM_PER_YARD).roundToInt()
        return if (yards > 0 && abs(yards * CM_PER_YARD - centimetres) <= 1.0) {
            AppText.named("venue_chip_pool_yd", AppText.whole(yards))
        } else {
            AppText.named("venue_chip_pool_m", AppText.whole((centimetres / CM_PER_M).roundToInt()))
        }
    }

    /** The sign's chips: one per known facility, with its glyph and word. */
    fun chips(venue: SiteVenue?): List<SignChip> = facilities(venue).mapNotNull { f -> chipWord(f, venue)?.let { SignChip(glyph(f), it) } }

    /** The facility of [venue] a [sport] is done on, the first that admits it with any sub-sport; null when none does. */
    fun facilityFor(sport: String, venue: SiteVenue?): String? =
        facilities(venue).firstOrNull { f -> SUB_SPORTS.any { VenueFacility.admits(f, sport, it) } }

    /** Sub-sports a facility may admit a sport under, for [facilityFor]: none, then a pool's dives. */
    private val SUB_SPORTS = persistentListOf(null, SubSport.POOL, SubSport.POOL_APNEA)

    private const val CM_PER_YARD = 91.44
    private const val CM_PER_M = 100.0
}
