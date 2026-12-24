package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.lexicon.Did
import io.ktor.http.Url
import io.ktor.http.encodeURLParameter

/**
 * Network endpoints and OAuth client identity. The app ships a local-stack config (docker PLC/PDS/AppView) and a production config; see
 * `composeApp`'s `NetworkConfigs`.
 */
data class AtprotoConfig(
    /** PLC directory used to resolve `did:plc`. */
    val plcUrl: String,
    /**
     * Optional service answering `com.atproto.identity.resolveHandle`, tried before DNS / well-known. Required for `.test` handles on the
     * local PDS, which have no DNS.
     */
    val handleResolverUrl: String?,
    val appViewUrl: String,
    /** The AppView's `did:web`, used as the `aud` of service-auth tokens. */
    val appViewDid: String,
    val oauth: OAuthClientConfig,
    /** The app's labeler, which reports go to (`atproto-proxy: <labelerDid>#atproto_labeler`); null where none is configured. */
    val labelerDid: Did? = null,
    /** The group host the app makes clubs on (clubs/club-hosting, design D1); null where none is configured, and Create club says so. */
    val groupHostUrl: String? = null,
    /**
     * Bluesky's public AppView, which sign-in's search of all Bluesky accounts calls directly once the person chose it
     * (auth/handle-typeahead). The real host everywhere, the local stack included, since the search is opt-in; tests point it at a mock.
     */
    val bskyPublicAppViewUrl: String = BSKY_PUBLIC_APPVIEW,
) {
    companion object {
        const val BSKY_PUBLIC_APPVIEW = "https://public.api.bsky.app"
    }
}

data class OAuthClientConfig(
    /** Either a loopback client id (`http://localhost?...`) or an HTTPS URL to client metadata (the native, web or admin client's). */
    val clientId: String,
    val redirectUri: String,
    val scope: String,
    /**
     * The client id for acting as a group's account through its host ([OAuthClient.forGroups]): the loopback client's own, else [clientId].
     */
    val groupClientId: String = clientId,
) {
    companion object {
        /** The scope every atproto OAuth client asks for; an app adds its own (the app's are `AppScopes`, in `:core-lexicon`). */
        const val BASE_SCOPE = "atproto"

        /**
         * ATProto "loopback" development client: no hosted metadata required. Only valid for redirect URIs on 127.0.0.1 / [::1], so this is
         * used by desktop and by the web target in development. Its client id spells out the scopes it may ask for, and a group host
         * refuses one over 2048 bytes (`org.atgrp.provisionGroup`), so acting as a group has an id of its own, declaring [groupScope]
         * alone, with its colons left as they are (a query may hold them) rather than escaped at three bytes each.
         */
        fun loopback(redirectUri: String, scope: String = BASE_SCOPE, groupScope: String = scope): OAuthClientConfig {
            fun idFor(declared: String) =
                "http://localhost?redirect_uri=${redirectUri.encodeURLParameter()}&scope=${declared.encodeURLParameter()}"
            val clientId = idFor(scope)
            val groupClientId = if (groupScope == scope) clientId else idFor(groupScope).replace("%3A", ":")
            return OAuthClientConfig(clientId, redirectUri, scope, groupClientId)
        }

        /** Where the AppView serves the web app's hosted client metadata (auth/web-client). */
        const val WEB_METADATA_PATH = "/oauth/web-client-metadata.json"

        /**
         * The web app served from a non-loopback [origin] (a tunnelled dev host or a deployed web host; auth/web-client): the AppView's
         * hosted web client, redirecting to the origin's root. The AppView lists the redirect only when its operator configured the origin
         * (`APPVIEW_WEB_ORIGINS`), and the authorization server fetches the metadata, so [appViewUrl] must be its public https URL.
         */
        fun hostedWeb(appViewUrl: String, origin: String, scope: String = BASE_SCOPE): OAuthClientConfig =
            OAuthClientConfig("${appViewUrl.trimEnd('/')}$WEB_METADATA_PATH", "${origin.trimEnd('/')}/", scope)

        /**
         * The web app's client for its page [origin] (auth/web-client): the loopback client on `127.0.0.1` or `[::1]` (the web app moves
         * `localhost` to the first), else [hostedWeb].
         */
        fun forWebOrigin(origin: String, appViewUrl: String, scope: String = BASE_SCOPE, groupScope: String = scope): OAuthClientConfig {
            val host = Url(origin).host.removePrefix("[").removeSuffix("]")
            return if (host == "127.0.0.1" || host == "::1") {
                loopback("${origin.trimEnd('/')}/", scope, groupScope)
            } else {
                hostedWeb(appViewUrl, origin, scope)
            }
        }
    }
}
