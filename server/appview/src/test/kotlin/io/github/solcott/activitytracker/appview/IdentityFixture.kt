package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.identity.ReservationOwner
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** Accounts and clubs with handles and names, trusted outside verifiers and reservations: shared by the identity tests. */
open class IdentityFixture : ClubFixture() {
    protected val operatorDid = Did("did:plc:operator")
    protected val bluesky = "did:plc:bskyverifier"
    protected val reindexed = mutableListOf<Did>()
    protected val operations = IdentityOperations(db, reindexVerifications = { verifier, _ -> reindexed += verifier }, clock = clock)

    /** [did]'s profile named [name] (none when null), its handle verified as [handle]. */
    protected fun athlete(did: String, handle: String, name: String?) {
        val fields = name?.let { """"displayName":"$it",""" }.orEmpty()
        commit(did, Nsid.ACTOR_PROFILE, "self", """{"${'$'}type":"${Nsid.ACTOR_PROFILE}",$fields"createdAt":"2026-10-01T00:00:00Z"}""")
        setHandle(did, handle)
    }

    protected fun setHandle(did: String, handle: String) =
        transaction(db) { Actors.update({ Actors.did eq did }) { it[Actors.handle] = handle } }

    protected fun setClubHandle(did: String, handle: String) =
        transaction(db) { Clubs.update({ Clubs.did eq did }) { it[Clubs.handle] = handle } }

    protected fun trust(verifier: String = bluesky, name: String = "Bluesky") = runBlocking {
        operations.trustVerifier(Did(verifier), name, operatorDid)
    }

    /** [verifier]'s `app.bsky.graph.verification` of [subject] at [rkey], as [handle] and [name]; null deletes it. */
    @Suppress("LongParameterList") // One named default per field of the record a test varies.
    protected fun verify(
        subject: String?,
        handle: String = "",
        name: String = "",
        verifier: String = bluesky,
        rkey: String = "3kver1",
        at: String = "2025-04-21T10:00:00Z",
    ) =
        commit(
            verifier,
            Nsid.BSKY_GRAPH_VERIFICATION,
            rkey,
            subject?.let {
                """{"${'$'}type":"${Nsid.BSKY_GRAPH_VERIFICATION}","subject":"$it","handle":"$handle",""" +
                    """"displayName":"$name","createdAt":"$at"}"""
            },
        )

    protected fun reserve(name: String, vararg owners: String, variants: List<String> = emptyList()): Long = runBlocking {
        operations.reserve(name, variants, owners.map { requireNotNull(ReservationOwner.parse(it)) }, notes = null, by = operatorDid)
    }

    protected suspend fun HttpClient.profileOf(actor: String, viewer: String? = alice): ProfileView {
        val response = query(GetProfile.method.nsid, "actor=${actor.encodeURLParameter()}", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), ProfileView.serializer())
    }

    protected suspend fun HttpClient.clubOf(club: String, viewer: String? = alice): GetClub.Output {
        val response = query(GetClub.method.nsid, "club=${club.encodeURLParameter()}", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetClub.Output.serializer())
    }
}
