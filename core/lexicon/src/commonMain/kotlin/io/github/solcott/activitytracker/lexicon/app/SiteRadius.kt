package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.github.solcott.activitytracker.lexicon.community.of
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement

// Helpers beside the generated SiteKind constants (feed.defs#siteKind): what both the apps and the AppView read of each kind
// (sites/site-kinds). The AppView's other settings for a kind (duplicates, activation, archiving, visits) are its own.

/** A site kind's radius bounds and the radius an athlete's new site of it starts with, in meters, all within [SiteRecord.radius]'s. */
data class SiteRadius(val min: Int, val max: Int, val default: Int) {
    init {
        require(min in MIN_RECORD_RADIUS..default && default <= max && max <= MAX_RECORD_RADIUS) { "radius bounds $min..$max ($default)" }
    }

    operator fun contains(radius: Int): Boolean = radius in min..max
}

/** [kind]'s radius bounds, or null for a kind this build doesn't know. */
fun SiteKind.radiusOf(kind: String?): SiteRadius? = RADII[kind]

/** [kind]'s radius bounds, or a dive site's for a kind this build doesn't know: what a screen drawing a site of [kind] uses. */
fun SiteKind.boundsOf(kind: String): SiteRadius = RADII[kind] ?: DIVE_RADIUS

/** Whether this build knows [kind]: the AppView indexes and serves only sites of known kinds. */
fun SiteKind.isKnown(kind: String?): Boolean = kind in RADII

/** The kinds this build knows ([isKnown]), in the lexicon's order: the AppView gives each its settings. */
val SiteKind.known: List<String>
    get() = all.filter { it in RADII }

/**
 * The sport whose icon marks a site of [kind] in the apps: [Sport.DIVE] for a dive site, [Sport.MOUNTAINEERING] for a summit, [Sport.HIKE]
 * for a pass, [Sport.CLIMB] for a crag, [Sport.SURF] for a surf spot, [Sport.SWIM] for a swim spot; null for a venue, whose sports follow
 * its facilities (its rows draw a facility glyph instead), and for a kind this build doesn't know.
 */
fun SiteKind.sportOf(kind: String?): String? =
    when (kind) {
        SiteKind.DIVE -> Sport.DIVE
        SiteKind.SUMMIT -> Sport.MOUNTAINEERING
        SiteKind.PASS -> Sport.HIKE
        SiteKind.CRAG -> Sport.CLIMB
        SiteKind.SURF -> Sport.SURF
        SiteKind.SWIM -> Sport.SWIM
        else -> null
    }

/** The lowest elevation a site may carry, in whole metres: [SiteRecord.elevation]'s minimum, which no generated constant states. */
const val SITE_MIN_ELEVATION: Int = -500

/** Every elevation a site may carry, in whole metres (sites/summits): what the importer keeps, the AppView indexes and the apps show. */
val SiteRecord.Companion.ELEVATIONS: IntRange
    get() = SITE_MIN_ELEVATION..SiteRecord.MAX_ELEVATION

/** Whether a site of [kind] carries an elevation the apps show (sites/summits): a summit or pass. */
fun SiteKind.showsElevation(kind: String?): Boolean = kind == SiteKind.SUMMIT || kind == SiteKind.PASS

/** [kind] as read from a record or view: absent means [SiteKind.DIVE], for a `feed.diveSite` or a handoff kept before sites had kinds. */
fun SiteKind.of(kind: String?): String = kind ?: SiteKind.DIVE

/**
 * A `feed.diveSite` as the `feed.site` of kind dive a move writes under its rkey (sites/site-moves): every field kept. The AppView also
 * reads an unmoved dive site this way.
 */
fun DiveSiteRecord.asSite(): SiteRecord =
    SiteRecord(
        kind = SiteKind.DIVE,
        name = name,
        lat = lat,
        lng = lng,
        radius = radius,
        source = source,
        license = license,
        createdAt = createdAt,
        attribution = attribution,
        derivedFrom = derivedFrom,
    )

/**
 * The `feed.diveSite` in [json] as a site of kind dive ([asSite]), or null when it doesn't decode: what a move writes (sites/site-moves),
 * which leaves a dive site it can't read as it is.
 */
fun DiveSiteRecord.Companion.decodeAsSiteOrNull(json: JsonElement): SiteRecord? =
    try {
        AtJson.decodeFromJsonElement(DiveSiteRecord.serializer(), json).asSite()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

/**
 * This site with its [SiteRecord.location] written from its integer centre (sites/site-records): a community geo of [SiteRecord.lat] and
 * [SiteRecord.lng] with seven decimals and its name, so other apps that read community locations can place it. Every writer of a new site
 * calls it.
 */
fun SiteRecord.withLocation(): SiteRecord = copy(location = CalendarLocation.Geo.of(latE7 = lat, lngE7 = lng, name = name))

/** A site of kind dive as the `feed.diveSite` released apps read, every field kept. */
fun SiteRecord.asDiveSite(): DiveSiteRecord =
    DiveSiteRecord(
        name = name,
        lat = lat,
        lng = lng,
        radius = radius,
        source = source,
        license = license,
        createdAt = createdAt,
        attribution = attribution,
        derivedFrom = derivedFrom,
    )

/** The record's radius range, in meters: the lexicon's `minimum` and `maximum` for [SiteRecord.radius]. */
private const val MIN_RECORD_RADIUS = 10
private const val MAX_RECORD_RADIUS = 5000

/** A dive site: 25 to 500 m, starting at 100 (what `feed.diveSite` allowed). */
private val DIVE_RADIUS = SiteRadius(min = 25, max = 500, default = 100)

/** A summit or pass: 10 to 100 m, 30 by default (sites/summits). Only the importer publishes them. */
private val SUMMIT_RADIUS = SiteRadius(min = 10, max = 100, default = 30)

/** A crag or boulder field: 20 to 1000 m, 75 by default (sites/crags). Only the importer publishes them. */
private val CRAG_RADIUS = SiteRadius(min = 20, max = 1000, default = 75)

/** A surf spot: 50 to 3000 m, 300 by default (sites/water-spots), since a kite session covers a whole bay. */
private val SURF_RADIUS = SiteRadius(min = 50, max = 3000, default = 300)

/** An indoor venue: 15 to 500 m, 60 by default (sites/venues). Only the importer publishes them. */
private val VENUE_RADIUS = SiteRadius(min = 15, max = 500, default = 60)

/** A swim spot: 25 to 500 m, 150 by default (sites/water-spots). */
private val SWIM_RADIUS = SiteRadius(min = 25, max = 500, default = 150)

private val RADII =
    mapOf(
        SiteKind.DIVE to DIVE_RADIUS,
        SiteKind.SUMMIT to SUMMIT_RADIUS,
        SiteKind.PASS to SUMMIT_RADIUS,
        SiteKind.CRAG to CRAG_RADIUS,
        SiteKind.SURF to SURF_RADIUS,
        SiteKind.SWIM to SWIM_RADIUS,
        SiteKind.VENUE to VENUE_RADIUS,
    )
