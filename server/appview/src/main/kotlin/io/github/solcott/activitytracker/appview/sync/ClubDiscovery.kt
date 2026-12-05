package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.appview.Outbound
import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.auth.AppViewSigningKey
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.ClubSightings
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.ensureClub
import io.github.solcott.activitytracker.appview.index.markClubHandleDue
import io.github.solcott.activitytracker.atproto.xrpc.RequestAuthenticator
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.activitytracker.lexicon.atproto.DescribeServer
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import java.io.IOException
import java.util.Base64
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.slf4j.LoggerFactory

/**
 * How the AppView finds clubs (clubs/club-records, design D4):
 * - [sighted]: an `org.atgrp.declaration` in a repo on Jetstream, which a group publishes while its meta is public. Its spaces are synced
 *   as far as they let the AppView read; it never asks to join a club only seen.
 * - [notified]: `club.notifyClub`, from an athlete of this app who made, joined or opened the club. For a club new to it, the AppView asks
 *   to join as a reader ([ClubJoiner]), which also tells a group from any other account: only a host that answers as a group's is synced. A
 *   club it already knows is only synced again, so a member's notice never undoes an owner turning the app's access off; it asks to join
 *   again only when the notice says `join`, as an owner turning it back on does.
 */
class ClubDiscovery(
    private val db: Database,
    private val syncer: SpaceSyncer,
    private val indexer: Indexer,
    private val joiner: ClubJoiner?,
    private val clock: Clock = Clock.System,
) : ClubSightings {
    private val log = LoggerFactory.getLogger(ClubDiscovery::class.java)

    /**
     * Writes the club's row and announces its spaces, looking nothing up: this runs on the Jetstream path, so the handle sweep checks the
     * handle soon after (identity/handle-verification).
     */
    override suspend fun sighted(club: Did) {
        found(club)
        indexer.identityChanges.handleDue(club)
    }

    /**
     * `notifyClub` from [caller] named [club], asking to join again when [join]. Returns false when nothing is synced: it isn't a group, or
     * it's new and its host couldn't be asked (tried again on the next notice), so an account that isn't a group never gets a club row.
     * Only the club itself asks again ([caller] is [club], with its own service auth): an owner turned the AppView's access off by removing
     * it, so nobody else, members included, can bring it back (clubs/club-hosting).
     */
    suspend fun notified(club: Did, caller: Did, join: Boolean = false): Boolean {
        val known = db.tx { !Clubs.select(Clubs.did).where { Clubs.did eq club.value }.empty() }
        // Without a signing key nothing can ask the host whether this is a group: only a club already known is synced again.
        if (!known && joiner == null) return false
        val again = join && caller == club
        if (join && !again) log.debug("Ignoring a join notice for {} from {}: only the club may ask again", club, caller)
        val answer = if (known && !again) null else joiner?.requestJoin(club)
        val group = answer != ClubJoiner.Answer.NOT_A_GROUP && (known || answer != ClubJoiner.Answer.FAILED)
        if (group) {
            found(club)
            // A client's request, not ingestion: the handle is checked before answering, and an unreachable check keeps what's stored.
            indexer.recheckClubHandle(club)
        }
        return group
    }

    companion object {
        /**
         * Club discovery for [syncer], told of the declarations [indexer] sees, asking to join with [signingKey] as [serviceDid] when there
         * is one.
         */
        @Suppress("LongParameterList") // What discovery, the join request and the sightings need.
        fun of(
            db: Database,
            syncer: SpaceSyncer,
            indexer: Indexer,
            outbound: Outbound,
            pds: PdsLookup,
            serviceDid: Did,
            signingKey: AppViewSigningKey?,
        ): ClubDiscovery {
            val joiner = signingKey?.let { ClubJoiner(outbound.guarded, pds, serviceDid, it.jwtAlg, it::sign) }
            return ClubDiscovery(db, syncer, indexer, joiner).also { indexer.clubSightings = it }
        }
    }

    /** [club]'s row, its handle check due now, and its spaces announced. */
    private suspend fun found(club: Did) {
        db.tx {
            ensureClub(club, clock.now().toEpochMilliseconds())
            markClubHandleDue(club)
        }
        ClubSpaceTypes.spacesOf(club).forEach { syncer.announce(it) }
        log.debug("Syncing club {}", club)
    }
}

/**
 * Asks a club's host to admit the AppView as a reader (`org.atgrp.requestJoin`, design D2), with service auth it signs with its own key for
 * the host's DID. An owner's client then approves it with the `app` role. Repeating it is harmless: the host answers an existing request or
 * membership.
 */
@Suppress("LongParameterList") // Where to ask, as whom, and how it signs.
class ClubJoiner(
    private val http: HttpClient,
    private val pds: PdsLookup,
    private val issuer: Did,
    /** The JWT `alg` of [sign]'s signatures. */
    private val alg: String,
    /** Signs the JWT signing input; a raw (`r || s`) low-S ECDSA signature. */
    private val sign: suspend (ByteArray) -> ByteArray,
    private val clock: Clock = Clock.System,
    private val random: Random = Random.Default,
) {
    private val log = LoggerFactory.getLogger(ClubJoiner::class.java)

    enum class Answer {
        /** Admitted, or a request is waiting. */
        ASKED,
        /** An invite-only club: the owner's client admits the AppView while the policy is approval. */
        CLOSED,
        NOT_A_GROUP,
        /** The host couldn't be reached or answered something else: tried again on the next notice. */
        FAILED,
    }

    suspend fun requestJoin(club: Did): Answer {
        val endpoint = pds.pdsFor(club) ?: return Answer.NOT_A_GROUP
        return try {
            val host = XrpcClient(http, endpoint).query(DescribeServer.method, NoParams).did
            val client = XrpcClient(http, endpoint, Bearer(token(host, Nsid.ATGRP_REQUEST_JOIN)))
            client.procedure(RequestJoin.method, RequestJoin.Input(club))
            Answer.ASKED
        } catch (e: XrpcException) {
            when (e.error) {
                GROUP_NOT_FOUND -> Answer.NOT_A_GROUP
                JOIN_CLOSED -> Answer.CLOSED
                else -> Answer.FAILED
            }
        } catch (e: IOException) {
            // Unreachable, or timed out (Ktor's timeouts are IOExceptions): asked again on the next notice.
            log.debug("Couldn't ask {} to admit the AppView: {}", club, e.toString())
            Answer.FAILED
        } catch (e: SerializationException) {
            log.debug("{}'s host answered something unreadable: {}", club, e.toString())
            Answer.FAILED
        }
    }

    /** Service auth from [issuer] to [audience] for [lxm], shaped as a PDS mints it: 60 s, a random `jti`. */
    private suspend fun token(audience: Did, lxm: String): String {
        val header = buildJsonObject {
            put("alg", alg)
            put("typ", "JWT")
        }
        val iat = clock.now().epochSeconds
        val payload = buildJsonObject {
            put("iss", issuer.value)
            put("aud", audience.value)
            put("lxm", lxm)
            put("iat", iat)
            put("exp", iat + LIFETIME.inWholeSeconds)
            put("jti", random.nextBytes(JTI_BYTES).toHexString())
        }
        val input = "${b64(header.toString().encodeToByteArray())}.${b64(payload.toString().encodeToByteArray())}"
        return "$input.${b64(sign(input.encodeToByteArray()))}"
    }

    private class Bearer(private val token: String) : RequestAuthenticator {
        override suspend fun authenticate(request: HttpRequestBuilder, nsid: String) {
            request.header(HttpHeaders.Authorization, "Bearer $token")
        }

        override suspend fun shouldRetry(response: HttpResponse) = false
    }

    private companion object {
        private val URL_ENCODER = Base64.getUrlEncoder().withoutPadding()

        fun b64(bytes: ByteArray): String = URL_ENCODER.encodeToString(bytes)

        const val GROUP_NOT_FOUND = "GroupNotFound"
        const val JOIN_CLOSED = "JoinClosed"
        val LIFETIME = 60.seconds
        const val JTI_BYTES = 16
    }
}
