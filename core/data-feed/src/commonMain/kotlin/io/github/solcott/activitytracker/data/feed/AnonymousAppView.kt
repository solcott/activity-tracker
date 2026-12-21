package io.github.solcott.activitytracker.data.feed

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.nullWhenNotFound
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActorSuggestion
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorPosts
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
import io.ktor.client.HttpClient

/**
 * The AppView's reads for a page shared with someone who isn't signed in (feed/signed-out-pages): no authenticator, so it answers as for a
 * stranger with no follows, Public only and never an opted-out athlete. Each read is null when the AppView answers `NotFound` (not served
 * to a viewer who isn't signed in, for whatever reason); any other failure throws. It stores nothing: no Room, no outbox, no cache.
 */
@SingleIn(AppScope::class)
@Inject
@Suppress("TooManyFunctions") // One per query a signed-out page reads.
class AnonymousAppView(http: HttpClient, config: AtprotoConfig) {
    private val appView =
        XrpcClient(
            http = http,
            serviceUrl = { config.appViewUrl },
            extraHeaders = mapOf(ClientFeatures.HEADER to ClientFeatures.supported.joinToString(",")),
        )

    /** The activity [uri], or null when it isn't served signed out. */
    suspend fun activity(uri: AtUri): ActivityView? = nullWhenNotFound {
        appView.query(GetActivity.method, GetActivity.Params(uri)).activity
    }

    /** [uri]'s streams at Public, or null when it has none served signed out. */
    suspend fun streams(uri: AtUri): GetActivityStreams.Output? = nullWhenNotFound {
        appView.query(GetActivityStreams.method, GetActivityStreams.Params(uri))
    }

    /** The post [uri], or null when it isn't served signed out. */
    suspend fun post(uri: AtUri): PostView? = nullWhenNotFound { appView.query(GetPost.method, GetPost.Params(uri)).post }

    /**
     * The accounts whose handle or name starts with [prefix] (2 to 64 characters), at most [SearchActorsTypeahead.MAX_LIMIT], for sign-in's
     * suggestions (auth/handle-typeahead). Throws on any failure, a rate limit included.
     */
    suspend fun suggestActors(prefix: String): List<ActorSuggestion> =
        appView.query(SearchActorsTypeahead.method, SearchActorsTypeahead.Params(prefix, limit = SearchActorsTypeahead.MAX_LIMIT)).actors

    /** The first page of [subject]'s comment threads served signed out (those written for everyone), or null when it isn't served. */
    suspend fun comments(subject: AtUri): GetComments.Output? = nullWhenNotFound {
        appView.query(GetComments.method, GetComments.Params(subject))
    }

    /** [actor]'s profile, its counts as served signed out (profile/signed-out-profile), or null when it isn't served. */
    suspend fun profile(actor: String): ProfileView? =
        nullWhen(GetProfile.PROFILE_NOT_FOUND) {
            appView.query(GetProfile.method, GetProfile.Params(actor))
        }

    /** A page of [actor]'s Public activities, newest first, or null when the athlete isn't served signed out. */
    suspend fun authorActivities(actor: String, cursor: String? = null): GetAuthorActivities.Output? =
        nullWhen(ACTOR_NOT_FOUND) {
            appView.query(GetAuthorActivities.method, GetAuthorActivities.Params(actor, cursor = cursor))
        }

    /** A page of [actor]'s Public posts, newest first, or null when the athlete isn't served signed out. */
    suspend fun authorPosts(actor: String, cursor: String? = null): GetAuthorPosts.Output? =
        nullWhen(ACTOR_NOT_FOUND) {
            appView.query(GetAuthorPosts.method, GetAuthorPosts.Params(actor, cursor = cursor))
        }

    /** The segment [uri] (segments/signed-out-segment-pages), or null when it isn't served signed out. */
    suspend fun segment(uri: AtUri): GetSegment.Output? = nullWhenNotFound { appView.query(GetSegment.method, GetSegment.Params(uri)) }

    /**
     * A page of [segment]'s [board] (the listed type with the most efforts when null) over [period] (all time when null), ranking Public
     * efforts only, with no viewer entry; null when the segment isn't served signed out.
     */
    suspend fun leaderboard(
        segment: AtUri,
        board: String? = null,
        period: String? = null,
        limit: Int? = null,
        cursor: String? = null,
    ): GetSegmentLeaderboard.Output? = nullWhenNotFound {
        appView.query(
            GetSegmentLeaderboard.method,
            GetSegmentLeaderboard.Params(segment, period = period, board = board, limit = limit, cursor = cursor),
        )
    }

    /** The trail, road or river [uri] with its served segments, or null when it isn't served signed out. */
    suspend fun path(uri: AtUri): GetPath.Output? = nullWhenNotFound { appView.query(GetPath.method, GetPath.Params(uri)) }

    /** The trails, roads and rivers among [uris] served signed out (at most [GetPaths.MAX_URIS]), leaving out the rest. */
    suspend fun paths(uris: List<AtUri>): List<PathView> =
        if (uris.isEmpty()) emptyList() else appView.query(GetPaths.method, GetPaths.Params(uris.take(GetPaths.MAX_URIS))).paths

    /** [path]'s conditions from Public reports and official status, or null when it isn't served signed out. */
    suspend fun pathConditions(path: AtUri): GetPathConditions.Output? = nullWhenNotFound {
        appView.query(GetPathConditions.method, GetPathConditions.Params(path))
    }

    /** A page of the photos of the segment or path [place] (its official one first), or null when it isn't served signed out. */
    suspend fun trailPhotos(place: AtUri, cursor: String? = null): GetTrailPhotos.Output? = nullWhenNotFound {
        val params =
            if (place.collection == Nsid.FEED_PATH) GetTrailPhotos.Params(path = place, cursor = cursor)
            else GetTrailPhotos.Params(segment = place, cursor = cursor)
        appView.query(GetTrailPhotos.method, params)
    }

    /** The amenities near the segment or path [place], or null when it isn't served signed out. */
    suspend fun placeAmenities(place: AtUri): GetPlaceAmenities.Output? = nullWhenNotFound {
        appView.query(GetPlaceAmenities.method, GetPlaceAmenities.Params(subject = place))
    }

    /**
     * [block]'s answer, or null when the AppView answers `NotFound` or [error]: the AppView names an account it doesn't serve
     * `ProfileNotFound` or `ActorNotFound`, never `NotFound`.
     */
    private inline fun <T> nullWhen(error: String, block: () -> T): T? =
        try {
            nullWhenNotFound(block)
        } catch (e: XrpcException) {
            if (e.error == error) null else throw e
        }

    private companion object {
        /** What the author lists answer for an account the AppView doesn't serve this viewer. */
        const val ACTOR_NOT_FOUND = "ActorNotFound"
    }
}
