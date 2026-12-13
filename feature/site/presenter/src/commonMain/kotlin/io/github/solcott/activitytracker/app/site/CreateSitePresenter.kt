package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.PublishCheck
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.checkThenPublish
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.rememberActivityRouteLoad
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberPublishChecks
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.visibility.mapIsPublic
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.PrivacySettings
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.sites.SitePublisher
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.ofSport
import io.github.solcott.activitytracker.lexicon.app.waterKindOf
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.activitytracker.location.toE7
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(CreateSiteScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // Loading the dive, its position and zones, then the form and publishing.
fun CreateSitePresenter(
    screen: CreateSiteScreen,
    navigator: Navigator,
    feed: FeedRepository,
    activities: ActivityRepository,
    privacy: PrivacyZones,
    sites: SiteRepository,
    publisher: SitePublisher,
): CreateSiteState {
    val uri = AtUri(screen.diveUri)
    // The zones are read fresh, since they decide whether a position that will be public may be.
    val load = rememberActivityRouteLoad(uri, feed, activities, privacy)
    val name = rememberTextFieldState()
    // The logbook's own site name, when it has one, starts the name.
    val seed = rememberFormSeed(load.content) { it.activity.effectiveRecord().dive?.site?.let(name::setTextAndPlaceCursorAtEnd) }
    var chosenRadius by rememberRetained { mutableStateOf<Int?>(null) }
    val checks = rememberPublishChecks<SiteView>()
    // Retained but not saved, as the dive site page's strips: Radius open at first.
    var openStrip by rememberRetained { mutableStateOf<CreateSiteStrip?>(CreateSiteStrip.Radius) }
    val flights = rememberSingleFlight()

    val activity = seed?.activity
    // A board session or open-water swim makes a spot (sites/water-spots); anything else a dive site.
    val kind = activity?.let { SiteKind.waterKindOf(it.record.sport, it.record.subSport) } ?: SiteKind.DIVE
    val bounds = SiteKind.boundsOf(kind)
    val radius = chosenRadius?.coerceIn(bounds.min, bounds.max) ?: bounds.default
    val track = seed?.track.orEmpty()
    // A dive site's and a swim spot's centre is the track's first position; a surf spot's the middle of where the session spent its time.
    val entry = if (kind == SiteKind.SURF) medianOf(track) else track.firstOrNull()
    val unavailable = seed?.let { unavailableFor(it.activity, kind, entry, track, it.zones) }
    val latE7 = entry?.latitude?.toE7()
    val lngE7 = entry?.longitude?.toE7()
    val outline =
        remember(unavailable, latE7, lngE7, radius) {
            if (unavailable == null && latE7 != null && lngE7 != null) siteOutline(latE7, lngE7, radius) else null
        }
    val namesDive = remember(activity) { activity?.let(::mapIsPublic) == true }
    val sports =
        remember(activity, kind) {
            listOfNotNull(WaterSport.ofSport(activity?.record?.sport).takeIf { kind == SiteKind.SURF }).toImmutableList()
        }
    // Read here so typing a name gives a new state.
    val title = name.text.toString().trim()

    return CreateSiteState(
        content = load.content.formContent(seeded = seed != null),
        loadErrorKind = load.loadErrorKind(UiError.Kind.LoadDivePosition),
        unavailable = unavailable,
        outline = outline,
        name = name,
        named = title.isNotEmpty() && title.length <= SiteRecord.MAX_NAME_GRAPHEMES,
        kind = kind,
        sports = sports,
        radius = radius,
        namesDive = namesDive,
        duplicates = checks.duplicates,
        limitReached = checks.limitReached,
        publishing = flights.isRunning(CreateSiteEvent.Publish),
        actionError = checks.error,
        openStrip = openStrip,
    ) { event ->
        when (event) {
            CreateSiteEvent.Back -> navigator.pop()
            CreateSiteEvent.Retry -> load.retry()
            is CreateSiteEvent.RadiusChanged -> chosenRadius = event.meters.coerceIn(bounds.min, bounds.max)
            is CreateSiteEvent.OpenSite -> navigator.goTo(SiteScreen(event.uri.value))
            is CreateSiteEvent.ToggleStrip -> openStrip = event.strip.takeIf { it != openStrip }
            CreateSiteEvent.Publish -> {
                val dive = activity ?: return@CreateSiteState
                if (unavailable != null || latE7 == null || lngE7 == null) return@CreateSiteState
                if (title.isEmpty() || title.length > SiteRecord.MAX_NAME_GRAPHEMES) return@CreateSiteState
                val source = StrongRef(dive.uri, dive.cid).takeIf { namesDive }
                flights.checkThenPublish(
                    key = CreateSiteEvent.Publish,
                    checks = checks,
                    check = { sites.check(latE7, lngE7, kind).let { PublishCheck(it.duplicates, it.remaining) } },
                    checkError = UiError.Kind.CheckDiveSite,
                    publish = {
                        val water = SiteWater(sports = sports.takeIf { it.isNotEmpty() })
                        publisher.create(uri, title, latE7, lngE7, radius, source, kind, water.takeIf { kind == SiteKind.SURF })
                    },
                    publishError = UiError.Kind.PublishDiveSite,
                    onPublished = { navigator.pop() },
                )
            }
        }
    }
}

/**
 * Why [activity] can't give a site of [kind], if it can't: it already visits a live one, it has no [centre], or the centre is one the
 * athlete's privacy settings hide: inside a zone, or within their hidden distance of the [track]'s start or end. A dive's or swim's centre
 * is the track's start, which any hidden distance covers.
 */
private fun unavailableFor(
    activity: ActivityView,
    kind: String,
    centre: LocationSample?,
    track: List<LocationSample>,
    zones: PrivacySettings,
): CreateSiteUnavailable? =
    when {
        activity.site?.let { SegmentStatus.of(it.status) in LIVE } == true -> CreateSiteUnavailable.AtSite
        centre == null -> CreateSiteUnavailable.NoPosition
        zones.hides(centre.latitude, centre.longitude) -> CreateSiteUnavailable.InsideZone
        zones.hideEndsMeters > 0 && (kind != SiteKind.SURF || nearEnds(centre, track, zones.hideEndsMeters)) ->
            CreateSiteUnavailable.HiddenStart
        else -> null
    }

/** Whether [centre] lies within [meters] of [track]'s first or last position. */
private fun nearEnds(centre: LocationSample, track: List<LocationSample>, meters: Int): Boolean =
    listOfNotNull(track.firstOrNull(), track.lastOrNull()).any { TrackMath.distanceMeters(centre, it) <= meters.toDouble() }

/**
 * The middle of where [track] spent its time (sites/water-spots): the median of its positions' latitudes and of their longitudes; null for
 * an empty track. The positions' own times stand for time spent, since a session records at a steady rate.
 */
internal fun medianOf(track: List<LocationSample>): LocationSample? {
    if (track.isEmpty()) return null
    fun median(values: List<Double>): Double =
        values.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
    return track.first().copy(latitude = median(track.map { it.latitude }), longitude = median(track.map { it.longitude }))
}

private val LIVE = setOf(SegmentStatus.PROPOSED, SegmentStatus.ACTIVE)
