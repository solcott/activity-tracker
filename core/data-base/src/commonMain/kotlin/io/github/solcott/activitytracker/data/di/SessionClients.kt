package io.github.solcott.activitytracker.data.di

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.space.ManagingApp
import io.github.solcott.activitytracker.atproto.space.SpaceClient
import io.github.solcott.activitytracker.atproto.space.SpaceCredentials
import io.github.solcott.activitytracker.atproto.xrpc.ServiceAuthAuthenticator
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.MANAGING_APP_FRAGMENT
import io.github.solcott.activitytracker.data.activity.AccountPacing
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.GrantStatus
import io.github.solcott.activitytracker.data.auth.grantStatusOf
import io.github.solcott.activitytracker.data.profile.AthleteSpaces
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.NoParamsSerializer
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.NotifySpace
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.ktor.client.HttpClient
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.parseQueryString
import io.ktor.http.parseUrl
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/**
 * XRPC clients for the signed-in account: [pds] writes to the user's repo with DPoP-bound tokens; [appView] reads aggregated views,
 * authenticated by service-auth JWTs minted by that PDS; [spaces] reads and writes atproto spaces. The Spaces binding key and credentials
 * live only as long as this session.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("LongParameterList") // Injected collaborators.
class SessionClients(
    private val session: OAuthSession,
    private val http: HttpClient,
    private val sessionManager: OAuthSessionManager,
    private val config: AtprotoConfig,
    identity: IdentityResolver,
    clock: Clock,
    pacing: OutboxPacing,
    private val marks: AccountMarks,
) {
    val did: Did = session.did

    /** This account's upload pacing, shared with any other session of it the app holds (data/outbox). */
    val pacing: AccountPacing = pacing.of(did)

    val handle: Handle = session.handle

    /**
     * Our OAuth client id as other apps fetch it, named in the `createdWith` of the `space.for-my.activity` records we write
     * (feed/formy-mirror): the session's own when it's an https URL, else the AppView-hosted client metadata (a web loopback session's),
     * else null in a local stack with neither.
     */
    val formyClientId: String? =
        config.oauth.clientId.takeIf { it.startsWith(HTTPS) }
            ?: "${config.appViewUrl.trimEnd('/')}/oauth/client-metadata.json".takeIf { it.startsWith(HTTPS) }

    /** The app's labeler, which reports go to; null where none is configured, and then the app offers no Report. */
    val labelerDid: Did? = config.labelerDid

    /** The account's PDS base URL. Follows the live session so a PDS migration picked up on refresh is respected. */
    val pdsUrl: String
        get() = sessionManager.session.value?.pdsUrl ?: session.pdsUrl

    /** The PDS's host name, without scheme or port, for showing the athlete where their data is; the whole URL when it has none. */
    val pdsHost: String
        get() = parseUrl(pdsUrl)?.host?.ifEmpty { null } ?: pdsUrl

    val pds: XrpcClient =
        XrpcClient(
            http = http,
            serviceUrl = { pdsUrl },
            authenticator = sessionManager.pdsAuthenticator,
            onRateLimit = this.pacing::heard,
            clock = clock,
            recordCheck = LexiconRecordCheck,
        )

    val appView: XrpcClient =
        XrpcClient(
            http = http,
            serviceUrl = { config.appViewUrl },
            // The AppView's service, not its bare DID: the audience the athlete set's rpc permission inherits (auth/service-auth).
            authenticator = ServiceAuthAuthenticator({ pds }, AppScopes.appViewAudience(config.appViewDid), clock),
            // What this build can show, so the AppView serves it (shared activities, feed/formy-activities).
            extraHeaders = mapOf(ClientFeatures.HEADER to ClientFeatures.supported.joinToString(",")),
        )

    /**
     * The AppView called with [serviceAuth], a service-auth JWT another account minted for the one method called: a club's, from its host,
     * so the AppView knows the club itself asked.
     */
    fun appViewAs(serviceAuth: String): XrpcClient =
        XrpcClient(http, { config.appViewUrl }, extraHeaders = mapOf(HttpHeaders.Authorization to "Bearer $serviceAuth"))

    /** The AppView's DID, the `aud` of a service-auth JWT for it. */
    val appViewDid: String
        get() = config.appViewDid

    val spaces: SpaceClient =
        SpaceClient(
            did = did,
            pds = pds,
            credentials = SpaceCredentials(pds, http, identity, clock = clock),
            http = http,
        )

    /** The athlete's tier spaces, shared so each is ensured, and announced to the AppView, once per session. */
    val tiers: AthleteSpaces =
        AthleteSpaces(
            spaces,
            ::managingApp,
            object : AthleteSpaces.SpaceMemory {
                override suspend fun known() = marks.knownSpaces(did)

                override suspend fun remember(skey: String) = marks.rememberSpace(did, skey)
            },
        ) { space ->
            appView.procedure(NotifySpace.method, NotifySpace.Input(space))
        }

    /**
     * Whether the athlete left Activity Tracker on another device (auth/leaving): the `self` space this device used is gone. Set by
     * [checkStillHere]; while it's true nothing is sent for the account until they discard or rejoin.
     */
    val accountLeft: StateFlow<Boolean>
        field = MutableStateFlow(false)

    private val leftCheck = Mutex()
    private var leftChecked = false

    /**
     * Checks, once per session unless [again], whether the athlete left Activity Tracker elsewhere ([AthleteSpaces.leftElsewhere]), and
     * returns [accountLeft]. A failed check (no connection) counts as still here and is tried again next time.
     */
    suspend fun checkStillHere(again: Boolean = false): Boolean = leftCheck.withLock {
        if (!leftChecked || again) {
            runSuspendCatching { tiers.leftElsewhere() }
                .onSuccess { left ->
                    leftChecked = true
                    if (left) accountLeft.value = true
                }
        }
        accountLeft.value
    }

    /** Marks the account as having left elsewhere, when a write found a space this device used gone. */
    fun markLeft() {
        accountLeft.value = true
    }

    /** Rejoin (auth/leaving): forgets the spaces this device used, so writes create them afresh, and lets the outbox send again. */
    suspend fun rejoin() {
        marks.forgetSpaces(did)
        tiers.reset()
        leftCheck.withLock { accountLeft.value = false }
    }

    /**
     * Whether the athlete's PDS serves Spaces, from a probe of a space method ([resolveSpacesSupport]). [SpacesSupport.Unknown] until that
     * answers, or when it fails, and then the scope alone decides, as before the check existed.
     */
    val spacesSupport: StateFlow<SpacesSupport>
        field = MutableStateFlow(SpacesSupport.Unknown)

    /**
     * Whether this session may use the athlete's tier spaces at all. One signed in before the `space:` scope existed can't, so it publishes
     * public activities only until the athlete signs in again; nor can one on a PDS without Spaces ([spacesSupport]).
     */
    val canUseSpaces: Boolean
        get() = hasSpacesScope && spacesSupport.value != SpacesSupport.Unsupported

    /**
     * Whether this session was granted the `space:` scope, whatever the PDS supports: without it, what the athlete has in spaces is
     * unreadable.
     */
    val hasSpacesScope: Boolean
        get() = athleteSpaceScopes.isNotEmpty()

    /**
     * Whether this session may write [collection] to the athlete's tier spaces. The PDS fills each `space:` grant with the collections the
     * space type declares when it issues the token, and refuses a write to any other with `ScopeMissingError`, so a session signed in
     * before the declaration listed [collection] can't write it. A grant that lists no collections is the scope as requested (no
     * declaration was filled in), and is taken to cover them all, as [canUseSpaces] does. Never on a PDS without Spaces.
     */
    fun canWriteToSpaces(collection: String): Boolean =
        spacesSupport.value != SpacesSupport.Unsupported &&
            athleteSpaceScopes.any { scope ->
                val collections = scopeParams(scope, "collection")
                collections.isEmpty() || "*" in collections || collection in collections
            }

    /**
     * Whether this session's sign-in grants everything the app asks for now: the athlete-space scope covering every collection the space
     * type declares (`AthleteSpaceType`), on a PDS not known to lack Spaces (auth/account-page). Follows [spacesSupport], so read it again
     * when that changes.
     */
    val grantStatus: GrantStatus
        get() =
            grantStatusOf(
                hasSpacesScope = hasSpacesScope,
                unsupported = spacesSupport.value == SpacesSupport.Unsupported,
                canDeleteSpaces = canDeleteSpaces,
                canWrite = ::canWriteToSpaces,
            )

    /**
     * Asks the athlete's PDS once whether it serves Spaces, at session start ([probeSpacesSupport]). A failed lookup leaves
     * [SpacesSupport.Unknown], so a flaky PDS never hides private data from an athlete who has it. PDSes still on releases before
     * `@atproto/pds` 0.6.0 have no spaces, so the check stays while they're around.
     */
    suspend fun resolveSpacesSupport() {
        if (spacesSupport.value != SpacesSupport.Unknown) return
        spacesSupport.value = pds.probeSpacesSupport()
    }

    private val athleteSpaceScopes: List<String> = session.scope.split(' ').filter { it.startsWith("space:${Nsid.SPACE_ATHLETE}") }

    /**
     * Whether this session's grant lets it [action] (`create`, `update` or `delete`) [collection] records in the athlete's repo
     * ([grantsRepoWrite]). A session signed in before the app asked for [collection] (feed/bluesky-cross-post's `app.bsky.feed.post`) may
     * do none of them, and signs in again first.
     */
    fun canWriteToRepo(collection: String, action: String): Boolean =
        grantsRepoWrite(sessionManager.session.value?.scope ?: session.scope, collection, action)

    /** [canWriteToRepo] now and after each change of the session's grant (signing in again). */
    fun canWriteToRepoUpdates(collection: String, action: String): Flow<Boolean> =
        sessionManager.session.map { canWriteToRepo(collection, action) }.distinctUntilChanged()

    /**
     * Whether the grant covers clubs (spaces/client-protocol): Atmosphere Groups' participation set, as asked for, or the `org.atgrp.*`
     * scopes a PDS grants in its place. A session from before clubs has neither, and Clubs offers to sign in again instead of joining.
     */
    val hasClubScopes: Boolean
        get() =
            (sessionManager.session.value?.scope ?: session.scope).split(' ').any { it == AtgrpScopes.PARTICIPATE || "org.atgrp." in it }

    /**
     * Whether this session may write [collection] into its own copy of clubs' discussion spaces (clubs/club-discussions): its `space:`
     * grant for [Nsid.SPACE_CLUB_DISCUSSION] covers it ([AppSpaceScopes.canWrite]). A session signed in before discussions has none, and is
     * refused before anything is written. Never on a PDS without Spaces.
     */
    fun canWriteToClubDiscussions(collection: String): Boolean =
        spacesSupport.value != SpacesSupport.Unsupported &&
            AppSpaceScopes.canWrite(sessionManager.session.value?.scope ?: session.scope, Nsid.SPACE_CLUB_DISCUSSION, collection)

    /**
     * Whether this session may write [collection] into its own copy of clubs' events spaces (clubs/club-events): an RSVP and its pace
     * group. A session signed in before events has no grant for [Nsid.SPACE_CLUB_EVENTS], and is refused before anything is written. Never
     * on a PDS without Spaces.
     */
    fun canWriteToClubEvents(collection: String): Boolean =
        spacesSupport.value != SpacesSupport.Unsupported &&
            AppSpaceScopes.canWrite(sessionManager.session.value?.scope ?: session.scope, Nsid.SPACE_CLUB_EVENTS, collection)

    /** Whether the grant lets the athlete delete their own spaces (the scope's `manage=delete`), which leaving needs (auth/leaving). */
    val canDeleteSpaces: Boolean
        get() = athleteSpaceScopes.any { "delete" in scopeParams(it, "manage") }

    private val managingAppLock = Mutex()
    private var resolvedManagingApp: String? = null

    /** The AppView's managing-app id for athletes' spaces, from its DID document ([ManagingApp.resolve]); looked up once per session. */
    suspend fun managingApp(): String = managingAppLock.withLock {
        resolvedManagingApp ?: ManagingApp.resolve(http, config.appViewUrl, MANAGING_APP_FRAGMENT).also { resolvedManagingApp = it }
    }
}

/**
 * Whether [e], a write's failure, means the athlete left Activity Tracker, here or on another device: nothing more may be sent for them,
 * which [SessionClients.accountLeft] then says.
 */
suspend fun SessionClients.saysTheyLeft(e: Throwable): Boolean =
    when {
        e is AthleteSpaces.AccountLeftException -> {
            markLeft()
            true
        }
        else -> e is XrpcException && e.error == SpaceErrors.SPACE_NOT_FOUND && checkStillHere(again = true)
    }

/** Whether the athlete's PDS serves atproto Spaces ([SessionClients.spacesSupport]). */
enum class SpacesSupport {
    Supported,
    Unsupported,

    /** Not asked yet, or the PDS didn't answer: the session's scope decides. */
    Unknown,
}

/**
 * `com.atproto.space.getSpace` with its required `space` left out, which a PDS serving Spaces refuses with [Space.GetSpace.INVALID_PARAMS]
 * before anything else, while one without forwards the unknown method to its AppView. Nothing decodes its output. Kept here, not beside
 * [Space.GetSpace.method], so the drift check (dev/lexicon-mirror) sees one descriptor per method.
 */
private val getSpaceWithoutParams = XrpcQuery(Space.GetSpace.method.nsid, NoParamsSerializer, JsonObject.serializer())

/**
 * Asks the PDS this client reaches whether it serves Spaces, for a session's start (authenticated, as the athlete) and the Create an
 * account page's host check (without auth) alike, by calling `com.atproto.space.getSpace` without its required `space`
 * ([getSpaceWithoutParams]).
 * - A PDS with Spaces (`@atproto/pds` 0.6.0 on) validates the call against the method's lexicon before anything else and refuses it with
 *   400 `InvalidRequest` "[Space.GetSpace.INVALID_PARAMS]: …": [SpacesSupport.Supported].
 * - One without forwards the unknown method to its AppView: as the athlete that's 501 `MethodNotImplemented` or another XRPC 4xx from the
 *   AppView, and 400 "No service configured for …" with no AppView. [SpacesSupport.Unsupported].
 * - Without auth, hosts forward only signed-in calls and answer 401 `AuthMissing` to any method they don't serve themselves, as
 *   `bsky.social`'s entryway does to every one; a 401 or 403 can't tell, a 5xx is the AppView failing behind the proxy, and a network
 *   failure or a body that isn't an XRPC error (a bare 404, an HTML page: not a PDS at all, or not reached) says nothing:
 *   [SpacesSupport.Unknown].
 *
 * The Spaces alpha said so with a temporary `describeServer` flag, `spacesAlpha`, which the beta dropped.
 */
suspend fun XrpcClient.probeSpacesSupport(): SpacesSupport = runSuspendCatching {
    query(getSpaceWithoutParams, NoParams)
}
    .fold(onSuccess = { SpacesSupport.Supported }, onFailure = { (it as? XrpcException)?.spacesSupport() ?: SpacesSupport.Unknown })

/** What a refused probe says ([probeSpacesSupport]). */
private fun XrpcException.spacesSupport(): SpacesSupport =
    when {
        status == HttpStatusCode.BadRequest.value && message.orEmpty().startsWith(Space.GetSpace.INVALID_PARAMS) -> SpacesSupport.Supported
        status == HttpStatusCode.Unauthorized.value || status == HttpStatusCode.Forbidden.value -> SpacesSupport.Unknown
        isXrpcError && (status == HttpStatusCode.NotImplemented.value || status in CLIENT_ERRORS) -> SpacesSupport.Unsupported
        else -> SpacesSupport.Unknown
    }

private val CLIENT_ERRORS = 400..499

/**
 * A non-public save refused before anything was written because the athlete's PDS doesn't host spaces ([SpacesSupport.Unsupported]). Unlike
 * a missing `space:` scope, signing in again doesn't help.
 */
class SpacesUnsupportedException : IllegalStateException("This server doesn't support private data yet")

/** The values of [name] in [scope]'s query (`space:<type>?collection=a&collection=b`). */
private fun scopeParams(scope: String, name: String): List<String> =
    parseQueryString(scope.substringAfter('?', ""), decode = false).getAll(name).orEmpty()

private const val HTTPS = "https://"

/**
 * Whether [granted], an OAuth grant, allows [action] (`create`, `update` or `delete`) on [collection] in the session's public repo:
 * `transition:generic`, `repo:*`, or a `repo:` scope naming [collection] whose actions, if listed, include it.
 */
fun grantsRepoWrite(granted: String, collection: String, action: String): Boolean =
    granted.split(' ').any { scope ->
        scope == "transition:generic" ||
            scope == "repo:*" ||
            (scope.substringBefore('?') == "repo:$collection" && scopeParams(scope, "action").let { it.isEmpty() || action in it })
    }
