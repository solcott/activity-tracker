package io.github.solcott.activitytracker.appview.places

import io.github.solcott.activitytracker.appview.AppViewConfig
import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.appview.api.invalidRequest
import io.github.solcott.activitytracker.appview.boundedCache
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.MIN_QUERY_LENGTH
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import org.slf4j.LoggerFactory

/**
 * `searchPlaces` (design D10): each signed-in caller's searches, at most [perCaller] in [window], answered from a day's cache by query or
 * asked of [search]. No query text is logged. Without a geocoder every search answers `PlaceSearchUnavailable`, and clients offer the map
 * pin alone.
 */
class PlaceSearchViews(
    private val search: PlaceSearch?,
    private val clock: Clock = Clock.System,
    private val perCaller: Int = DEFAULT_PER_CALLER,
    private val window: Duration = 1.hours,
) {
    private val answers = boundedCache<String, SearchPlaces.Output>(ANSWERS, ttl = 1.days, clock = clock)
    private val searches = boundedCache<Did, ArrayDeque<Instant>>(CALLERS, ttl = window, clock = clock)

    suspend fun places(caller: Did, params: SearchPlaces.Params): SearchPlaces.Output {
        val geocoder = search ?: unavailable()
        val query = params.q.trim().replace(SPACES, " ")
        if (query.length !in SearchPlaces.MIN_QUERY_LENGTH..SearchPlaces.MAX_Q_LENGTH) {
            invalidRequest("q must be ${SearchPlaces.MIN_QUERY_LENGTH} to ${SearchPlaces.MAX_Q_LENGTH} characters")
        }
        val limit = Paging.clamp(params.limit, max = SearchPlaces.MAX_LIMIT, default = DEFAULT_LIMIT)
        countSearch(caller)
        val key = "${query.lowercase()}|$limit"
        answers.getIfPresent(key)?.let {
            return it
        }
        val places =
            try {
                geocoder.search(query, limit)
            } catch (e: PlaceSearchFailed) {
                log.warn("Place search failed: {}", e.message)
                unavailable()
            }
        return SearchPlaces.Output(places, attribution = geocoder.attribution).also { answers.put(key, it) }
    }

    /** Counts a search against [caller]'s allowance, refusing once it's used up in [window]. */
    private fun countSearch(caller: Did) {
        val now = clock.now()
        val recent = searches.get(caller) { ArrayDeque() }
        synchronized(recent) {
            while (recent.firstOrNull()?.let { now - it >= window } == true) recent.removeFirst()
            if (recent.size >= perCaller) {
                throw XrpcError(
                    HttpStatusCode.TooManyRequests.value,
                    SearchPlaces.RATE_LIMIT_EXCEEDED,
                    "Too many place searches; try again later",
                )
            }
            recent.addLast(now)
        }
        searches.put(caller, recent)
    }

    private fun unavailable(): Nothing =
        throw XrpcError(HttpStatusCode.ServiceUnavailable.value, SearchPlaces.PLACE_SEARCH_UNAVAILABLE, "Place search isn't available")

    companion object {
        /** `searchPlaces` over the configured Photon, or answering unavailable without one. */
        fun of(config: AppViewConfig.PlaceSearchConfig?, http: HttpClient): PlaceSearchViews =
            PlaceSearchViews(config?.let { PhotonPlaceSearch(http, it.url, it.country) })

        private const val DEFAULT_LIMIT = 8
        private const val DEFAULT_PER_CALLER = 60
        private const val ANSWERS = 10_000L
        private const val CALLERS = 100_000L
        private val SPACES = Regex("\\s+")
        private val log = LoggerFactory.getLogger(PlaceSearchViews::class.java)
    }
}
