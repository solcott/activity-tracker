package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.OutsideVerifications
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Outside verifications (identity/outside-verifications): indexing only trusted verifiers' records, and when one counts. */
class OutsideVerificationsTest : IdentityFixture() {
    /** Carol, whose key signs her own requests, as Maya Lindqvist. */
    private val maya = carol
    private val other = "did:plc:otherverifier"

    private fun stored() =
        transaction(db) { OutsideVerifications.selectAll().map { it[OutsideVerifications.uri] to it[OutsideVerifications.displayName] } }

    @Test
    fun anUntrustedAuthorsVerificationIsNotStored() {
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        assertEquals(emptyList(), stored())
        assertTrue(transaction(db) { Actors.selectAll().where { Actors.did eq bluesky }.empty() }, "a verifier never becomes an actor")
    }

    @Test
    fun aTrustedVerifiersRecordIsIndexedIdempotentlyReplacedAndDeleted() {
        trust()
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        assertEquals(listOf("at://$bluesky/${Nsid.BSKY_GRAPH_VERIFICATION}/3kver1" to "Maya Lindqvist"), stored())
        verify(maya, "mayalindqvist.com", "Maya L.")
        assertEquals("Maya L.", stored().single().second, "an update replaces the row")
        verify(null)
        assertEquals(emptyList(), stored())
    }

    @Test
    fun untrustingDropsItsRowsAndTrustingQueuesItsReindex() = runBlocking {
        trust()
        assertEquals(listOf(Did(bluesky)), reindexed, "trusting reads its earlier records")
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        assertEquals(1, operations.untrustVerifier(Did(bluesky)))
        assertEquals(emptyList(), stored())
        verify(maya, "mayalindqvist.com", "Maya Lindqvist", rkey = "3kver2")
        assertEquals(emptyList(), stored(), "nothing is kept once untrusted")
        assertNull(operations.untrustVerifier(Did(bluesky)))
    }

    @Test
    fun aRecordIndexedBeforeTheSubjectJoinsCountsOnceTheyDo() = testApplication {
        start()
        trust()
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        athlete(maya, "mayalindqvist.com", "Maya Lindqvist")
        val verified = client.profileOf(maya).verifiedBy.orEmpty().single()
        assertEquals(Did(bluesky), verified.verifier)
        assertEquals("Bluesky", verified.name)
        assertEquals(Instant.parse("2025-04-21T10:00:00Z"), verified.createdAt)
    }

    @Test
    fun theOperatorsNameShowsWhateverTheVerifierCallsItself() = testApplication {
        start()
        trust(name = "Bluesky")
        athlete(maya, "mayalindqvist.com", "Maya Lindqvist")
        verify(maya, "MayaLindqvist.com", "Maya Lindqvist")
        commit(
            bluesky,
            Nsid.ACTOR_PROFILE,
            "self",
            """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"Official Verification Service"}""",
        )
        assertEquals("Bluesky", client.profileOf(maya).verifiedBy.orEmpty().single().name, "handles compare lowercased")
        runBlocking { operations.renameVerifier(Did(bluesky), "Bluesky Social") }
        assertEquals("Bluesky Social", client.profileOf(maya).verifiedBy.orEmpty().single().name)
    }

    @Test
    fun aChangedNamePausesItForTheSubjectAlone() = testApplication {
        start()
        trust()
        athlete(maya, "mayalindqvist.com", "Maya Lindqvist 🇸🇪")
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        val others = client.profileOf(maya, viewer = alice)
        assertNull(others.verifiedBy)
        assertNull(others.verificationPaused, "another athlete sees no chip at all")
        val own = client.profileOf(maya, viewer = maya)
        assertNull(own.verifiedBy)
        val paused = own.verificationPaused.orEmpty().single()
        assertEquals("Maya Lindqvist", paused.verifiedName)
        assertEquals(Handle("mayalindqvist.com"), paused.verifiedHandle)
        // Verified again under the new name, it counts again.
        verify(maya, "mayalindqvist.com", "Maya Lindqvist 🇸🇪", rkey = "3kver2")
        assertEquals(1, client.profileOf(maya, viewer = maya).verifiedBy.orEmpty().size)
        assertNull(client.profileOf(maya, viewer = maya).verificationPaused)
    }

    @Test
    fun aHandleThatNoLongerVerifiesEndsIt() = testApplication {
        start()
        trust()
        athlete(maya, "mayalindqvist.com", "Maya Lindqvist")
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        setHandle(maya, Handle.INVALID.value)
        assertNull(client.profileOf(maya).verifiedBy)
    }

    @Test
    fun namesCompareAfterNfc() = testApplication {
        start()
        trust()
        // "Åsa" composed in the profile, decomposed in the verification.
        athlete(maya, "mayalindqvist.com", "Åsa")
        verify(maya, "mayalindqvist.com", "Åsa")
        assertEquals(1, client.profileOf(maya).verifiedBy.orEmpty().size)
    }

    @Test
    fun severalVerifiersFollowTheOperatorsOrder() = testApplication {
        start()
        trust(other, "Other")
        trust(bluesky, "Bluesky")
        athlete(maya, "mayalindqvist.com", "Maya Lindqvist")
        verify(maya, "mayalindqvist.com", "Maya Lindqvist")
        verify(maya, "mayalindqvist.com", "Maya Lindqvist", verifier = other)
        assertEquals(listOf("Other", "Bluesky"), client.profileOf(maya).verifiedBy.orEmpty().map { it.name })
        runBlocking { operations.moveVerifier(Did(bluesky), up = true) }
        assertEquals(listOf("Bluesky", "Other"), client.profileOf(maya).verifiedBy.orEmpty().map { it.name })
        // Basic views, as search and lists name the athlete, carry it too.
        val found = client.query(SearchActors.method.nsid, "q=maya", alice)
        val actor = decode(found.bodyAsText(), SearchActors.Output.serializer()).actors.single()
        assertEquals(listOf("Bluesky", "Other"), actor.verifiedBy.orEmpty().map { it.name })
    }

    @Test
    fun aClubIsMatchedByItsNameAndItsManagersSeeAPause() = testApplication {
        start()
        trust()
        val club = "did:plc:slcoclub"
        club(club, "Salt Lake County", memberships = mapOf(alice to listOf(ClubRole.OWNER), bob to listOf(ClubRole.MEMBER)))
        setClubHandle(club, "slco.gov")
        verify(club, "slco.gov", "Salt Lake County")
        assertEquals("Bluesky", client.clubOf(club, viewer = bob).club.basic.verifiedBy.orEmpty().single().name)
        verify(club, "slco.gov", "SLCo")
        assertNull(client.clubOf(club, viewer = bob).club.basic.verificationPaused)
        assertEquals("SLCo", client.clubOf(club, viewer = alice).club.basic.verificationPaused.orEmpty().single().verifiedName)
    }

    @Test
    fun aVerificationSetsNoClassAndGrantsNothing() = testApplication {
        start()
        trust()
        athlete(maya, "draper.ut.us", "Draper")
        verify(maya, "draper.ut.us", "Draper")
        val profile = client.profileOf(maya)
        assertEquals(1, profile.verifiedBy.orEmpty().size)
        assertNull(profile.organization, "it makes no organization")
    }
}
