package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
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
)

data class OAuthClientConfig(
    /** Either a loopback client id (`http://localhost?...`) or an HTTPS URL to client metadata (the native, web or admin client's). */
    val clientId: String,
    val redirectUri: String,
    val scope: String,
) {
    companion object {
        /**
         * A member's grant in clubs' discussion spaces (clubs/club-discussions): reading them, and writing `club.thread`, `feed.comment`
         * and `feed.like` into their own copy, in any club (`authority=*`; the club's host decides by their roles). The collections are
         * named, since the space type's declaration also lists `club.pin`, which only the club writes.
         */
        const val CLUB_DISCUSSION_SCOPE =
            "space:${Nsid.SPACE_CLUB_DISCUSSION}?authority=*&collection=${Nsid.CLUB_THREAD}&collection=${Nsid.FEED_COMMENT}" +
                "&collection=${Nsid.FEED_LIKE}&action=read&action=create&action=update&action=delete"

        /**
         * A member's grant in clubs' events spaces (clubs/club-events): reading them, and writing their `calendar.rsvp` and
         * `club.rsvpDetails` into their own copy, in any club. The collections are named, since the declaration also lists the events and
         * their details, which only the club writes.
         */
        const val CLUB_EVENTS_SCOPE =
            "space:${Nsid.SPACE_CLUB_EVENTS}?authority=*&collection=${Nsid.CALENDAR_RSVP}&collection=${Nsid.CLUB_RSVP_DETAILS}" +
                "&action=read&action=create&action=update&action=delete"

        /**
         * Scopes: identity, generic repo/blob access (narrow to `repo:<nsid>` scopes once PDSes widely support them), and the athlete space
         * type: reading any athlete's spaces (`authority=*`, still gated by each space's policy), reading their own, writing records and
         * creating and updating their own spaces. The PDS adds the space type's declared collections at sign-in, so it must resolve the
         * declaration (`lexicons/.../space/athlete.json`). Clubs add Atmosphere Groups' participation set ([AtgrpScopes.PARTICIPATE]):
         * reading clubs' meta, writing one's own confirmation in a club's members space, one's own invite inbox, and joining, leaving and
         * reporting; the PDS resolves it from `atgrp.org`'s lexicons (locally, from `lexicons.test`). It goes before the space scope, which
         * the PDS's granted scope extends with the declared collections. Club discussions add writing threads, comments and likes into
         * one's own copy of any club's discussion space ([CLUB_DISCUSSION_SCOPE]), and club events answering them in one's own copy of any
         * club's events space ([CLUB_EVENTS_SCOPE]), both before the athlete space scope, which stays last.
         */
        const val DEFAULT_SCOPE =
            "atproto transition:generic ${AtgrpScopes.PARTICIPATE} $CLUB_DISCUSSION_SCOPE $CLUB_EVENTS_SCOPE " +
                "space:${Nsid.SPACE_ATHLETE}?authority=*&action=read&action=read_self&action=create" +
                "&action=update&action=delete&manage=create&manage=update&manage=delete"

        /**
         * What the app asks for as a club's account (clubs/club-hosting, design D6), from `provisionGroup` or signing in to the club:
         * managing it (roles, memberships, rules, about, config) and writing its club space's profile. A group host grants a space write
         * only for the collections a scope names, reading no declaration, so the profile is named. The host narrows a grant to the member's
         * roles. It also creates the club's discussion space and writes `club.pin` there, pinning and unpinning threads
         * (clubs/club-discussions), and creates its events space and writes events and their details there, which moderators may do too
         * (clubs/club-events). It writes the club's labels (`com.atproto.label.record`) into both, taking down or hiding what's reported
         * there (clubs/club-moderation); its labels on members' accounts go in the members space, which [AtgrpScopes.MANAGE_ADMIN] covers,
         * as do the host's moderation queries. The `rpc` permission lets the club mint service auth for `notifyClub`, which only the club
         * itself may send to have the AppView ask to join again (clubs/club-hosting); `aud=*` since the AppView's DID differs per
         * environment. An organization club also writes its stewardship application into its club space, and creates its trails space and
         * writes trail updates there as the club, which members with the `steward` role may do too (clubs/trail-stewards). Owners and
         * admins also set the club's goals in its club space (goals/club-goals).
         */
        const val CLUB_SCOPE =
            "atproto ${AtgrpScopes.MANAGE_ADMIN} space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}" +
                "&collection=${Nsid.CLUB_STEWARDSHIP_APPLICATION}&collection=${Nsid.CLUB_GOAL}&action=read&action=create" +
                "&action=update&action=delete&manage=create&manage=update " +
                "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_PIN}&collection=${Nsid.LABEL_RECORD}" +
                "&action=read&action=create&action=update&action=delete&manage=create&manage=update " +
                "space:${Nsid.SPACE_CLUB_EVENTS}?collection=${Nsid.CALENDAR_EVENT}&collection=${Nsid.CLUB_EVENT_DETAILS}" +
                "&collection=${Nsid.LABEL_RECORD}&action=read" +
                "&action=create&action=update&action=delete&manage=create&manage=update " +
                "space:${Nsid.SPACE_CLUB_TRAILS}?collection=${Nsid.CLUB_TRAIL_UPDATE}" +
                "&action=read&action=create&action=update&action=delete&manage=create&manage=update rpc:${Nsid.CLUB_NOTIFY_CLUB}?aud=*"

        /**
         * Every scope the app may ask for, which its client metadata's `scope` declares: an authorization server, and a group host's
         * `provisionGroup`, grant only those. Signing in asks for [DEFAULT_SCOPE] alone.
         */
        val DECLARED_SCOPE: String = (DEFAULT_SCOPE.split(' ') + CLUB_SCOPE.split(' ')).distinct().joinToString(" ")

        /**
         * ATProto "loopback" development client: no hosted metadata required. Only valid for redirect URIs on 127.0.0.1 / [::1], so this is
         * used by the web target in development.
         */
        fun loopback(redirectUri: String, scope: String = DEFAULT_SCOPE): OAuthClientConfig {
            val declared = (scope.split(' ') + DECLARED_SCOPE.split(' ')).distinct().joinToString(" ")
            val clientId = "http://localhost?redirect_uri=${redirectUri.encodeURLParameter()}&scope=${declared.encodeURLParameter()}"
            return OAuthClientConfig(clientId, redirectUri, scope)
        }

        /** Where the AppView serves the web app's hosted client metadata (auth/web-client). */
        const val WEB_METADATA_PATH = "/oauth/web-client-metadata.json"

        /**
         * The web app served from a non-loopback [origin] (a tunnelled dev host or a deployed web host; auth/web-client): the AppView's
         * hosted web client, redirecting to the origin's root. The AppView lists the redirect only when its operator configured the origin
         * (`APPVIEW_WEB_ORIGINS`), and the authorization server fetches the metadata, so [appViewUrl] must be its public https URL.
         */
        fun hostedWeb(appViewUrl: String, origin: String, scope: String = DEFAULT_SCOPE): OAuthClientConfig =
            OAuthClientConfig("${appViewUrl.trimEnd('/')}$WEB_METADATA_PATH", "${origin.trimEnd('/')}/", scope)

        /**
         * The web app's client for its page [origin] (auth/web-client): the loopback client on `127.0.0.1` or `[::1]` (the web app moves
         * `localhost` to the first), else [hostedWeb].
         */
        fun forWebOrigin(origin: String, appViewUrl: String): OAuthClientConfig {
            val host = Url(origin).host.removePrefix("[").removeSuffix("]")
            return if (host == "127.0.0.1" || host == "::1") loopback("${origin.trimEnd('/')}/") else hostedWeb(appViewUrl, origin)
        }
    }
}
