package io.github.solcott.activitytracker.data.di

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.space.ManagingApp
import io.github.solcott.activitytracker.atproto.space.SpaceClient
import io.github.solcott.activitytracker.atproto.space.SpaceCredentials
import io.github.solcott.activitytracker.atproto.xrpc.ServiceAuthAuthenticator
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.data.activity.AccountPacing
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.GrantStatus
import io.github.solcott.activitytracker.data.auth.grantStatusOf
import io.github.solcott.activitytracker.data.profile.AthleteSpaces
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.NotifySpace
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atproto.DescribeServer
import io.ktor.client.HttpClient
import io.ktor.http.parseQueryString
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    /** The app's labeler, which reports go to; null where none is configured, and then the app offers no Report. */
    val labelerDid: Did? = config.labelerDid

    /** The account's PDS base URL. Follows the live session so a PDS migration picked up on refresh is respected. */
    val pdsUrl: String
        get() = sessionManager.session.value?.pdsUrl ?: session.pdsUrl

    val pds: XrpcClient =
        XrpcClient(
            http = http,
            serviceUrl = { pdsUrl },
            authenticator = sessionManager.pdsAuthenticator,
            onRateLimit = this.pacing::heard,
            clock = clock,
        )

    val appView: XrpcClient =
        XrpcClient(
            http = http,
            serviceUrl = config.appViewUrl,
            authenticator = ServiceAuthAuthenticator({ pds }, config.appViewDid, clock),
        )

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
     * Whether the athlete's PDS serves Spaces, from its `describeServer` ([resolveSpacesSupport]). [SpacesSupport.Unknown] until that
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
     * type declares (`AthleteSpaceDeclaration`), on a PDS not known to lack Spaces (auth/account-page). Follows [spacesSupport], so read it
     * again when that changes.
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
     * Asks the athlete's PDS once whether it serves Spaces, at session start ([describedSpacesSupport]). A failed lookup leaves
     * [SpacesSupport.Unknown], so a flaky PDS never hides private data from an athlete who has it. When upstream drops the flag, delete
     * this and [spacesSupport].
     */
    suspend fun resolveSpacesSupport() {
        if (spacesSupport.value != SpacesSupport.Unknown) return
        spacesSupport.value = pds.describedSpacesSupport()
    }

    private val athleteSpaceScopes: List<String> = session.scope.split(' ').filter { it.startsWith("space:${Nsid.SPACE_ATHLETE}") }

    /**
     * Whether the grant covers clubs (spaces/client-protocol): Atmosphere Groups' participation set, as asked for, or the `org.atgrp.*`
     * scopes a PDS grants in its place. A session from before clubs has neither, and Clubs offers to sign in again instead of joining.
     */
    val hasClubScopes: Boolean
        get() =
            (sessionManager.session.value?.scope ?: session.scope).split(' ').any { it == AtgrpScopes.PARTICIPATE || "org.atgrp." in it }

    /** Whether the grant lets the athlete delete their own spaces (the scope's `manage=delete`), which leaving needs (auth/leaving). */
    val canDeleteSpaces: Boolean
        get() = athleteSpaceScopes.any { "delete" in scopeParams(it, "manage") }

    private val managingAppLock = Mutex()
    private var resolvedManagingApp: String? = null

    /** The AppView's managing-app id for athletes' spaces, from its DID document ([ManagingApp.resolve]); looked up once per session. */
    suspend fun managingApp(): String = managingAppLock.withLock {
        resolvedManagingApp ?: ManagingApp.resolve(http, config.appViewUrl).also { resolvedManagingApp = it }
    }
}

/** Whether the athlete's PDS serves atproto Spaces ([SessionClients.spacesSupport]). */
enum class SpacesSupport {
    Supported,
    Unsupported,

    /** Not asked yet, or the PDS didn't answer: the session's scope decides. */
    Unknown,
}

/**
 * Asks the PDS this client reaches whether it serves Spaces, for a session's start and the Create an account page's host check alike: the
 * Spaces alpha's `describeServer` says so with a temporary `spacesAlpha: true`, and a PDS that answers without it can't host spaces.
 * [SpacesSupport.Unknown] when it doesn't answer. When upstream drops the flag, delete this with [SpacesSupport].
 */
suspend fun XrpcClient.describedSpacesSupport(): SpacesSupport = runSuspendCatching {
    query(DescribeServer.method, NoParams)
}
    .map { if (it.spacesAlpha == true) SpacesSupport.Supported else SpacesSupport.Unsupported }
    .getOrDefault(SpacesSupport.Unknown)

/**
 * A non-public save refused before anything was written because the athlete's PDS doesn't host spaces ([SpacesSupport.Unsupported]). Unlike
 * a missing `space:` scope, signing in again doesn't help.
 */
class SpacesUnsupportedException : IllegalStateException("This server doesn't support private data yet")

/** The values of [name] in [scope]'s query (`space:<type>?collection=a&collection=b`). */
private fun scopeParams(scope: String, name: String): List<String> =
    parseQueryString(scope.substringAfter('?', ""), decode = false).getAll(name).orEmpty()
