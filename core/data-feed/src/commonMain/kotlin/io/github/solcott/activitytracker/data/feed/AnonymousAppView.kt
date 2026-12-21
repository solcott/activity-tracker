package io.github.solcott.activitytracker.data.feed

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.data.nullWhenNotFound
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActorSuggestion
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
import io.ktor.client.HttpClient

/**
 * The AppView's reads for a page shared with someone who isn't signed in (feed/signed-out-pages): no authenticator, so it answers as for a
 * stranger with no follows, Public only and never an opted-out athlete. Each read is null when the AppView answers `NotFound` (not served
 * to a viewer who isn't signed in, for whatever reason); any other failure throws. It stores nothing: no Room, no outbox, no cache.
 */
@SingleIn(AppScope::class)
@Inject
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
}
