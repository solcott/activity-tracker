package io.github.solcott.activitytracker.data.auth

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.app.BskyActorSuggestion
import io.github.solcott.activitytracker.lexicon.app.BskySearchActorsTypeahead
import io.ktor.client.HttpClient

/** What Bluesky's search answered for a prefix. */
sealed interface BlueskySuggestions {
    /** The search is off on this device, so nothing was sent. */
    data object Off : BlueskySuggestions

    data class Found(val actors: List<BskyActorSuggestion>) : BlueskySuggestions

    /** Bluesky didn't answer usefully (rate limited, unreachable, an error): the list shows our matches alone. */
    data object Unavailable : BlueskySuggestions
}

/**
 * Bluesky's public AppView, called with no authenticator and only while [BlueskySearchSetting] is on (auth/handle-typeahead, design D5):
 * what's typed goes to Bluesky directly, never through our AppView. Nothing is stored.
 */
@SingleIn(AppScope::class)
@Inject
class BlueskyPublicAppView(http: HttpClient, config: AtprotoConfig, private val setting: BlueskySearchSetting, logger: Logger) {
    private val log = logger.withTag("BlueskyPublicAppView")
    private val client = XrpcClient(http = http, serviceUrl = { config.bskyPublicAppViewUrl })

    /**
     * Accounts whose handle or name starts with [prefix], at most [limit]; [BlueskySuggestions.Off] without asking while the setting is
     * off.
     */
    suspend fun suggest(prefix: String, limit: Int = LIMIT): BlueskySuggestions {
        if (!setting.isEnabled()) return BlueskySuggestions.Off
        return runSuspendCatching {
                client.query(BskySearchActorsTypeahead.method, BskySearchActorsTypeahead.Params(q = prefix, limit = limit)).actors
            }
            .fold(
                onSuccess = { BlueskySuggestions.Found(it.take(limit)) },
                onFailure = { error ->
                    log.d { "Bluesky's search failed: ${error::class.simpleName}" }
                    BlueskySuggestions.Unavailable
                },
            )
    }

    companion object {
        const val LIMIT = 8
    }
}
