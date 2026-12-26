package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.di.SpacesSupport
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.MAX_METERS
import io.github.solcott.activitytracker.lexicon.app.MIN_RADIUS_METERS
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.PrivacyCircle
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.toE7
import io.github.solcott.activitytracker.location.trim
import io.github.solcott.activitytracker.location.trimPieces
import io.github.solcott.dataresult.DataError
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlin.time.Clock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The athlete's privacy zones (stored centers, already offset) and how many meters of each route's start and end they hide (0: off). */
data class PrivacySettings(val zones: List<PrivacyZone> = emptyList(), val hideEndsMeters: Int = 0) {
    /** The zones as the circles a track is trimmed by. */
    val circles: List<PrivacyCircle>
        get() = zones.map { PrivacyCircle.fromE7(it.latitudeE7, it.longitudeE7, it.radiusMeters) }

    /**
     * Whether ([latitude], [longitude]) lies inside one of the zones. The hidden start and end distance doesn't count here: it hides a
     * route's ends, which a lone position doesn't have.
     */
    fun hides(latitude: Double, longitude: Double): Boolean = circles.any { it.contains(latitude, longitude) }

    /** [route] without what these settings hide. */
    fun trim(route: List<LocationSample>): List<LocationSample> = TrackMath.trim(route, circles, hideEndsMeters.toDouble())

    /**
     * [route] without what these settings hide, as the stretches left shown: split where it comes back out of a zone or the hidden ends,
     * and where its polyline breaks (a [combined] route per member as [CombinedRoute.segments] cuts it, a single one where [RouteBreaks]
     * does), so nothing joins one stretch to the next. What a segment track holds.
     */
    fun pieces(route: List<LocationSample>, combined: Boolean = false): List<List<LocationSample>> {
        val parts = if (combined) CombinedRoute.segments(route) else RouteBreaks.segments(route)
        return parts.flatMap { TrackMath.trimPieces(it, circles, hideEndsMeters.toDouble()) }
    }

    /**
     * The first and last positions of [route] that these settings leave shown, trimmed as it's published (a [combined] route per member, as
     * [RouteTrim.segmentedPolylineOf] does): where its map's start and end markers go. Null when everything is hidden.
     */
    fun shownEnds(route: List<LocationSample>, combined: Boolean = false): ShownEnds? {
        val shown = (if (combined) CombinedRoute.segments(route) else listOf(route)).map { trim(it) }.filter { it.isNotEmpty() }
        return if (shown.isEmpty()) null else ShownEnds(shown.first().first(), shown.last().last())
    }

    /** These settings within the lexicon's bounds: radii and hidden ends clamped, at most [PrivacyZonesRecord.MAX_ZONES] zones. */
    fun clamped(): PrivacySettings =
        PrivacySettings(
            zones.take(PrivacyZonesRecord.MAX_ZONES).map {
                it.copy(radiusMeters = clampRadius(it.radiusMeters), label = it.label?.trim()?.ifEmpty { null })
            },
            hideEndsMeters.coerceIn(0, PrivacyZonesRecord.MAX_METERS),
        )

    companion object {
        val NONE = PrivacySettings()

        fun clampRadius(meters: Int) = meters.coerceIn(PrivacyZonesRecord.MIN_RADIUS_METERS, PrivacyZonesRecord.MAX_METERS)

        fun of(record: PrivacyZonesRecord) = PrivacySettings(record.zones.orEmpty(), record.hideEndsMeters ?: 0).clamped()
    }
}

/** How a route is trimmed when it's written: by settings read from the PDS ([Known]), or not yet known ([Unknown], so not drawn at all). */
sealed interface RouteTrim {
    /** The polyline a single activity's [route] is published with: trimmed as a whole, then broken ([RouteBreaks]), or none. */
    fun polylineOf(route: List<LocationSample>): SegmentedPolyline?

    /**
     * A combined activity's polyline: [route] broken into [CombinedRoute.segments] wherever no member recorded a position for a while, each
     * trimmed on its own (each may start or end at home), then joined with the breaks marked. Null when nothing is left.
     */
    fun segmentedPolylineOf(route: List<LocationSample>): SegmentedPolyline?

    /** [settings] as saved at [revision] (null: never saved, so nothing is hidden). */
    data class Known(val settings: PrivacySettings, val revision: String?) : RouteTrim {
        override fun polylineOf(route: List<LocationSample>): SegmentedPolyline? = ActivityDraft.polylineOf(settings.trim(route))

        override fun segmentedPolylineOf(route: List<LocationSample>): SegmentedPolyline? =
            SegmentedPolyline.of(CombinedRoute.segments(route).map { settings.trim(it) })
    }

    /** The zones couldn't be read this session: the route is written without a polyline, never an untrimmed one. */
    data object Unknown : RouteTrim {
        override fun polylineOf(route: List<LocationSample>): SegmentedPolyline? = null

        override fun segmentedPolylineOf(route: List<LocationSample>): SegmentedPolyline? = null
    }
}

/** How a publish trims its routes: [trim], and whether that was read fresh just now rather than a fallback. */
class PublishTrim(val trim: RouteTrim, val fresh: Boolean)

/**
 * An activity published this session without a fresh read of the zones, kept so it can be trimmed again once they're read: at [visibility],
 * with its Map category at [mapTier], where its polyline goes. It holds no route points, so a batch import published while the zones can't
 * be read keeps only a few fields per activity: [RouteTrimmer] reads each route back from its track, queued or sent.
 */
data class StaleRoute(val uri: AtUri, val visibility: String, val mapTier: String, val trimmedWith: RouteTrim)

/** An athlete already has [PrivacyZonesRecord.MAX_ZONES] zones. */
class TooManyZonesException : IllegalStateException("At most ${PrivacyZonesRecord.MAX_ZONES} privacy zones")

/** The zones as [PrivacyZones.refresh] reads them for showing: [Known], or [Unreadable] with why, so they can't be shown or changed. */
sealed interface ZonesRead {
    /** Read now, or the last read this session when this one failed. */
    data class Known(val trim: RouteTrim.Known) : ZonesRead

    /** Nothing could be read this session; [reason] is why the read now failed. */
    data class Unreadable(val reason: DataError) : ZonesRead
}

/** Zones can't be added to: they couldn't be read, and saving over them from nothing would drop them. */
class ZonesUnreadableException : IllegalStateException("Couldn't read your privacy zones")

/**
 * The athlete's privacy zones: the `actor.privacyZones` record in their `self` space, which every polyline is trimmed by before it's
 * written. Read fresh for every publish ([forPublish]), since a stale read publishes a route the athlete has since hidden; when a read
 * fails it falls back to the last read this session, and with none to [RouteTrim.Unknown], so an unreadable zone set hides the route rather
 * than showing it. A batch ([withReadOnce]) reads once for its own publishes only, and a save or read during it replaces that read for the
 * rest. Activities published without a fresh read, or whose read was replaced before they finished ([published]), are remembered
 * ([takeStale]) to be trimmed again by the zones once they're read. Saves are direct calls, like [ActivityDefaults]: a privacy setting that
 * silently applied later would be the wrong failure.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // Reads, saves, the batch and the stale routes share the zones' state.
class PrivacyZones(private val clients: SessionClients, private val clock: Clock, logger: Logger) {
    private val log = logger.withTag("PrivacyZones")
    /** Reads and saves of the zones, one at a time: held across their PDS calls. */
    private val mutex = Mutex()

    /** [last] and [stale], held only for in-memory work, never across a PDS call, and taken after [mutex] when both are. */
    private val state = Mutex()
    private var last: RouteTrim.Known? = null
    private val stale = mutableMapOf<String, StaleRoute>()

    /** Random for new zones' offsets; replaced in tests. */
    var random: Random = Random.Default

    /** The last settings read or saved this session; null until one has been. */
    val current: StateFlow<PrivacySettings?>
        field = MutableStateFlow<PrivacySettings?>(null)

    /** The revision of this session's last save; null before one. [ActivityRepository.repairRoutesOnSave] re-trims on each. */
    val saved: StateFlow<String?>
        field = MutableStateFlow<String?>(null)

    /**
     * Whether this session can read the athlete's zones: one signed in before the `space:` scope can't, though another session may have
     * saved some. A PDS without Spaces holds none, which counts as read.
     */
    val canRead: Boolean
        get() = clients.hasSpacesScope || clients.spacesSupport.value == SpacesSupport.Unsupported

    /** Whether this session can save zones: not one signed in before its `space:` grant listed them. */
    val canSave: Boolean
        get() = clients.canWriteToSpaces(Nsid.ACTOR_PRIVACY_ZONES)

    /**
     * How to trim a route published now: the zones read fresh, or inside [withReadOnce] the batch's read, unless this session has saved or
     * read other zones since, which replace it.
     */
    suspend fun forPublish(): PublishTrim {
        val batch = currentCoroutineContext()[BatchRead]?.takeIf { it.owner === this }?.trim
        return if (batch == null) mutex.withLock { read().let { PublishTrim(it.trim, it.fresh) } }
        else state.withLock { last?.takeIf { it != batch.trim }?.let { PublishTrim(it, fresh = true) } ?: batch }
    }

    /**
     * Runs [block] with the zones read once for every publish in it, as a logbook import queues hundreds. Only [block]'s coroutines see
     * that read: any other publish meanwhile reads for itself. Inside another [withReadOnce] it keeps that one's read.
     */
    suspend fun <T> withReadOnce(block: suspend () -> T): T {
        if (currentCoroutineContext()[BatchRead]?.owner === this) return block()
        val trim = mutex.withLock { read().let { PublishTrim(it.trim, it.fresh) } }
        return withContext(BatchRead(this, trim)) { block() }
    }

    /**
     * Remembers [uri], published at [visibility] with its map at [mapTier] and trimmed with [with], to trim again by the zones once they're
     * read ([takeStale]) when it has a [route], unless they were read fresh for it and are still the latest: a save or read since replaced
     * them. Only the route's size is kept in mind: [RouteTrimmer] reads it back from its track. Returns [with] as the rest of the publish
     * should take it, not fresh when it was replaced.
     */
    suspend fun published(
        uri: AtUri,
        visibility: String,
        mapTier: String,
        route: List<LocationSample>,
        with: PublishTrim,
    ): PublishTrim = state.withLock {
        val current = if (with.fresh && with.trim == last) with else PublishTrim(with.trim, fresh = false)
        if (route.size >= 2 && !current.fresh) stale[requireNotNull(uri.rkey)] = StaleRoute(uri, visibility, mapTier, with.trim)
        current
    }

    /**
     * Puts back [route], taken by [takeStale] but not trimmed again (its track couldn't be read just then), so a later
     * [RouteTrimmer.trimStale] tries again; a publish of it since replaces it.
     */
    internal suspend fun restore(route: StaleRoute) = state.withLock { stale.getOrPut(requireNotNull(route.uri.rkey)) { route } }

    /**
     * The activities this session published by zones other than [latest], removed from the list: [RouteTrimmer] trims them again. Ones
     * trimmed by [latest] already are dropped.
     */
    suspend fun takeStale(latest: RouteTrim.Known): List<StaleRoute> = state.withLock {
        val taken = stale.values.filter { it.trimmedWith != latest }
        stale.clear()
        taken
    }

    /** Whether any activity waits to be trimmed again ([takeStale]). */
    suspend fun hasStale(): Boolean = state.withLock { stale.isNotEmpty() }

    /**
     * The settings read now, as Settings shows them on opening: the last read this session when this one fails, and [ZonesRead.Unreadable]
     * with why when there is none.
     */
    suspend fun refresh(): ZonesRead = mutex.withLock {
        val read = read()
        (read.trim as? RouteTrim.Known)?.let(ZonesRead::Known) ?: ZonesRead.Unreadable(read.failure ?: DataError.Unknown())
    }

    /** The zones as the PDS holds them now; null when they can't be read (offline, or a record that doesn't decode). */
    suspend fun readFresh(): RouteTrim.Known? = mutex.withLock { read().takeIf { it.fresh }?.trim as? RouteTrim.Known }

    /**
     * Saves [settings] (clamped) under a new revision and returns them. Zones keep the centers they have; add new ones with [add], which
     * offsets them. Throws if the PDS can't be reached, keeping the zones saved before, and refuses a session that can't write them.
     */
    suspend fun save(settings: PrivacySettings): PrivacySettings = mutex.withLock { write(settings.clamped()) }

    /**
     * Adds a zone of [radiusMeters] around ([latitude], [longitude]), its stored center offset by up to half the radius, to the zones as
     * read now. Throws [TooManyZonesException] when there are already [PrivacyZonesRecord.MAX_ZONES], and [ZonesUnreadableException] when
     * they can't be read.
     */
    suspend fun add(latitude: Double, longitude: Double, radiusMeters: Int, label: String? = null): PrivacySettings = mutex.withLock {
        val now = read().takeIf { it.fresh }?.trim as? RouteTrim.Known ?: throw ZonesUnreadableException()
        if (now.settings.zones.size >= PrivacyZonesRecord.MAX_ZONES) throw TooManyZonesException()
        val radius = PrivacySettings.clampRadius(radiusMeters)
        val (lat, lon) = PrivacyCircle.offsetCenter(latitude, longitude, radius.toDouble(), random)
        val zone =
            PrivacyZone(latitudeE7 = lat.toE7(), longitudeE7 = lon.toE7(), radiusMeters = radius, label = label?.trim()?.ifEmpty { null })
        write(now.settings.copy(zones = now.settings.zones + zone).clamped())
    }

    private suspend fun write(settings: PrivacySettings): PrivacySettings {
        clients.requireSpacesFor(Visibility.SELF, Nsid.ACTOR_PRIVACY_ZONES)
        val revision = Tid.next(clock)
        val record =
            PrivacyZonesRecord(
                revision = revision,
                zones = settings.zones.ifEmpty { null },
                hideEndsMeters = settings.hideEndsMeters.takeIf { it > 0 },
            )
        clients.writeSelfRecord(Nsid.ACTOR_PRIVACY_ZONES, RKEY, PrivacyZonesRecord.serializer(), record)
        remember(RouteTrim.Known(settings, revision))
        saved.value = revision
        return settings
    }

    /** The zones now; [Read.fresh] when that's a fresh read rather than the last one this session or [RouteTrim.Unknown]. */
    private suspend fun read(): Read {
        // A PDS without Spaces can't hold zones, so there are none. A session without the scope can't read zones another one saved, so
        // they're unknown, and its routes go out with no polyline until the athlete signs in again.
        val withoutSpaces =
            when {
                clients.spacesSupport.value == SpacesSupport.Unsupported ->
                    Read(RouteTrim.Known(PrivacySettings.NONE, null).also { remember(it) }, fresh = true)
                !clients.hasSpacesScope ->
                    Read(RouteTrim.Unknown, fresh = false, failure = DataError.Unknown(message = "No space: scope to read the self space"))
                else -> null
            }
        if (withoutSpaces != null) return withoutSpaces
        val answer = outcomeOf { clients.readSelfRecord(Nsid.ACTOR_PRIVACY_ZONES, RKEY, PrivacyZonesRecord.serializer()) }
        // Hide rather than guess: a failed read, a refusal, or a record another client wrote that doesn't decode.
        val (known, failure) =
            when (answer) {
                is Outcome.Data ->
                    when (val read = answer.data) {
                        is SpaceRead.Found ->
                            read.value?.let { RouteTrim.Known(PrivacySettings.of(it), it.revision) to null }
                                ?: (null to DataError.Serialization)
                        SpaceRead.NotFound -> RouteTrim.Known(PrivacySettings.NONE, null) to null
                        SpaceRead.NoAccess -> null to DataError.Unknown(message = "No access to the self space")
                    }
                is Outcome.Error -> null to answer.cause.also { log.w { "Couldn't read the athlete's privacy zones: $it" } }
                Outcome.Loading -> null to DataError.Unknown()
            }
        return if (known != null) Read(known.also { remember(it) }, fresh = true)
        else Read(state.withLock { last } ?: RouteTrim.Unknown, fresh = false, failure = failure)
    }

    /** What [read] found: [trim] to use, whether it's [fresh], and why the read failed when it isn't. */
    private class Read(val trim: RouteTrim, val fresh: Boolean, val failure: DataError? = null)

    private suspend fun remember(known: RouteTrim.Known) = state.withLock {
        last = known
        current.value = known.settings
    }

    private companion object {
        val RKEY = PrivacyZonesRecord.RKEY
    }
}

/** The zones [PrivacyZones.withReadOnce] read for its publishes, seen only by the coroutines it runs, and only by its [owner]. */
private class BatchRead(val owner: PrivacyZones, val trim: PublishTrim) : AbstractCoroutineContextElement(BatchRead) {
    companion object Key : CoroutineContext.Key<BatchRead>
}

/** [PrivacyZones.refresh] as the zones screen loads it: [Outcome.Loading], then the settings, or why they can't be read. */
fun PrivacyZones.zonesOutcome(): Flow<Outcome<PrivacySettings>> = flow {
    emit(Outcome.Loading)
    emit(
        when (val read = refresh()) {
            is ZonesRead.Known -> Outcome.Data(read.trim.settings, Origin.Network)
            is ZonesRead.Unreadable -> Outcome.Error(read.reason, Origin.Network)
        },
    )
}

/** The first ([start]) and last ([end]) positions of a route that privacy settings leave shown. */
data class ShownEnds(val start: LocationSample, val end: LocationSample)
