package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.RepoReindexes
import io.github.solcott.activitytracker.appview.db.VouchMayVouch
import io.github.solcott.activitytracker.appview.db.Vouches
import io.github.solcott.activitytracker.appview.identity.ReservationOwner
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.segments.Boundary
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.location.GeoPoint
import io.ktor.client.HttpClient
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Vouches (clubs/delegated-verification): what is indexed, and when one counts and shows. */
class VouchesTest : VouchFixture() {
    private fun stored() =
        transaction(db) { Vouches.selectAll().map { Triple(it[Vouches.authorDid], it[Vouches.subjectDid], it[Vouches.relation]) } }

    private fun mayVouch() = transaction(db) { VouchMayVouch.selectAll().map { it[VouchMayVouch.kind] } }

    private suspend fun HttpClient.club(did: String, viewer: String? = bob): ClubView = clubOf(did, viewer).club

    @Test
    fun anAthletesVouchIsNotStoredAndMakesThemNoActor() {
        orgClub(pcc, "Park City Composite", "pcmtb.bsky.social", OrganizationKind.TEAM)
        vouch(carol, pcc, "pcmtb.bsky.social", "Park City Composite")
        assertEquals(emptyList(), stored())
        assertTrue(transaction(db) { Actors.selectAll().where { Actors.did eq carol }.empty() }, "a vouch never makes an actor")
    }

    @Test
    fun anOrganizationsVouchIsIndexedIdempotentlyReplacedAndDeleted() {
        nicaAccount()
        orgClub(league, "Utah League", "utahmtb.org", OrganizationKind.LEAGUE)
        vouch(nica, league, "UtahMTB.org", "Utah League", kind = OrganizationKind.LEAGUE, mayVouch = listOf("team", "spaceship"))
        vouch(nica, league, "UtahMTB.org", "Utah League", kind = OrganizationKind.LEAGUE, mayVouch = listOf("team", "spaceship"))
        assertEquals(listOf(Triple(nica, league, VouchRelation.TEAM)), stored())
        assertEquals(listOf("team"), mayVouch(), "only known kinds are kept")
        assertEquals("utahmtb.org", transaction(db) { Vouches.selectAll().single()[Vouches.handle] }, "handles are kept lowercased")
        vouch(nica, league, "utahmtb.org", "Utah League", relation = "sponsor")
        assertEquals(VouchRelation.MEMBER, stored().single().third, "an unknown relation reads as member")
        assertEquals(emptyList(), mayVouch())
        vouch(nica, league, null)
        assertEquals(emptyList(), stored())
    }

    @Test
    fun anEditByAnAuthorNoLongerAnOrganizationDropsTheKeptVersion() {
        nicaAccount()
        orgClub(league, "Utah League", "utahmtb.org", OrganizationKind.LEAGUE)
        vouch(nica, league, "utahmtb.org", "Utah League", kind = OrganizationKind.LEAGUE)
        assertEquals(1, stored().size)
        commit(nica, Nsid.ACTOR_ORGANIZATION, "self", null)
        vouch(nica, league, "utahmtb.org", "Utah League", kind = OrganizationKind.LEAGUE, relation = VouchRelation.MEMBER)
        assertEquals(emptyList(), stored())
    }

    @Test
    fun aVouchKeyedByAnythingButItsSubjectOrOfItselfIsIgnored() {
        nicaAccount()
        orgClub(league, "Utah League", "utahmtb.org", OrganizationKind.LEAGUE)
        vouch(nica, league, "utahmtb.org", "Utah League", rkey = "3kvouch1")
        vouch(nica, nica, "nica.org", "NICA")
        assertEquals(emptyList(), stored())
    }

    @Test
    fun aVouchOfASubjectTooLongToKeepIsDropped() {
        nicaAccount()
        val long = "did:plc:" + "a".repeat(300)
        vouch(nica, long, "long.example", "Long")
        assertEquals(emptyList(), stored())
    }

    @Test
    fun becomingAnOrganizationQueuesAReindexOfItsVouches() {
        club(league, "Utah League")
        setKind(league, OrganizationKind.LEAGUE)
        val run = transaction(db) { RepoReindexes.selectAll().where { RepoReindexes.did eq league }.single() }
        assertEquals(Nsid.ACTOR_VOUCH, run[RepoReindexes.collections])
        assertFalse(run[RepoReindexes.resyncSpaces])
        setKind(league, OrganizationKind.TEAM)
        assertEquals(1, transaction(db) { RepoReindexes.selectAll().where { RepoReindexes.did eq league }.count() }, "only once")
    }

    @Test
    fun anAccountsLaterDeclarationQueuesAReindexOfItsVouches() {
        athlete(nica, "nica.org", "NICA")
        assertTrue(transaction(db) { RepoReindexes.selectAll().where { RepoReindexes.did eq nica }.empty() })
        nicaAccount()
        val run = transaction(db) { RepoReindexes.selectAll().where { RepoReindexes.did eq nica }.single() }
        assertEquals(Nsid.ACTOR_VOUCH, run[RepoReindexes.collections])
    }

    @Test
    fun anAthleteSubjectShowsNothing() = testApplication {
        start()
        nicaAccount()
        trustNica()
        athlete(carol, "carol.test", "Carol")
        vouch(nica, carol, "carol.test", "Carol")
        assertNull(client.profileOf(carol).verifiedBy)
        assertNull(client.profileOf(carol, viewer = carol).verificationPaused)
    }

    @Test
    fun aRootsOwnVouchComesBeforeItsDelegatedOne() = testApplication {
        start()
        chain()
        vouch(nica, pcc, "pcmtb.bsky.social", "Park City Composite", at = "2026-05-01T10:00:00Z")
        val sources = client.club(pcc).basic.verifiedBy.orEmpty()
        assertEquals(listOf(null, Did(league)), sources.map { it.via?.did })
    }

    @Test
    fun anAccountLiesWhereItsLinkedClubIs() = testApplication {
        start()
        chain(region = utah)
        val boise = "did:plc:boiseaccount"
        val boiseClub = "did:plc:boisestaff"
        orgAccount(boise, "boise.org", "Boise Composite", OrganizationKind.TEAM, club = boiseClub)
        club(boiseClub, "Boise Staff")
        setKind(boiseClub, ClubKind.CLUB, home = 43.6 to -116.2, org = boise)
        vouch(league, boise, "boise.org", "Boise Composite")
        assertNull(client.profileOf(boise).verifiedBy, "its linked club is in Idaho")
        setKind(boiseClub, ClubKind.CLUB, home = 40.7 to -111.9, org = boise)
        assertEquals(1, client.profileOf(boise).verifiedBy.orEmpty().size, "and now in Utah")
    }

    @Test
    fun aDirectAndADelegatedVouchShowAsVerifiedBySources() = testApplication {
        start()
        chain()
        val direct = client.club(league).basic.verifiedBy.orEmpty().single()
        assertEquals(Did(nica), direct.verifier)
        assertEquals("NICA", direct.name)
        assertEquals(VerificationSource.VOUCH, direct.source)
        assertEquals(VouchRelation.MEMBER, direct.relation)
        assertNull(direct.via)
        assertEquals(false, direct.writerIsClub, "NICA is an account")
        val delegated = client.club(pcc).basic.verifiedBy.orEmpty().single()
        assertEquals(Did(nica), delegated.verifier, "a delegated vouch shows under its root")
        assertEquals(VouchRelation.TEAM, delegated.relation)
        assertEquals(Did(league), delegated.via?.did)
        assertEquals("Utah League", delegated.via?.displayName)
        assertEquals(Handle("utahmtb.org"), delegated.via?.handle)
        assertEquals(true, delegated.writerIsClub, "the league that wrote it is a club, whose page is a club's")
    }

    @Test
    fun anOutsideVerificationAndAVouchFollowTheOperatorsOrder() = testApplication {
        start()
        trust(bluesky, "Bluesky")
        chain()
        verify(league, "utahmtb.org", "Utah League")
        assertEquals(listOf("Bluesky", "NICA"), client.club(league).basic.verifiedBy.orEmpty().map { it.name })
        runBlocking { operations.moveVerifier(Did(nica), up = true) }
        assertEquals(listOf("NICA", "Bluesky"), client.club(league).basic.verifiedBy.orEmpty().map { it.name })
        runBlocking { operations.setCountsOutside(Did(bluesky), false) }
        assertEquals(listOf("NICA"), client.club(league).basic.verifiedBy.orEmpty().map { it.name })
    }

    @Test
    fun countsOutsideOffStopsItsOutsideVerificationsAlone() = testApplication {
        start()
        nicaAccount()
        trustNica()
        athlete(carol, "carol.test", "Carol")
        verify(carol, "carol.test", "Carol", verifier = nica)
        assertEquals(1, client.profileOf(carol).verifiedBy.orEmpty().size)
        runBlocking { operations.setCountsOutside(Did(nica), false) }
        assertNull(client.profileOf(carol).verifiedBy)
    }

    @Test
    fun aKindOutsideTheTrustDoesNotCount() = testApplication {
        start()
        nicaAccount()
        trustNica(kinds = setOf(OrganizationKind.LEAGUE))
        orgClub(pcc, "Park City Composite", "pcmtb.bsky.social", OrganizationKind.TEAM)
        vouch(nica, pcc, "pcmtb.bsky.social", "Park City Composite")
        assertNull(client.club(pcc).basic.verifiedBy)
    }

    @Test
    fun aRegionAdmitsOnlyOrganizationsInsideIt() = testApplication {
        start()
        chain(region = utah)
        orgClub(idaho, "Boise Composite", "boisemtb.org", OrganizationKind.TEAM, home = 43.6 to -116.2)
        orgClub("did:plc:nowhere", "Nowhere Team", "nowhere.org", OrganizationKind.TEAM)
        vouch(league, idaho, "boisemtb.org", "Boise Composite")
        vouch(league, "did:plc:nowhere", "nowhere.org", "Nowhere Team")
        assertEquals(1, client.club(pcc).basic.verifiedBy.orEmpty().size)
        assertNull(client.club(idaho).basic.verifiedBy, "outside the region")
        assertNull(client.club("did:plc:nowhere").basic.verifiedBy, "no location never lies in a region")
    }

    @Test
    fun aRenamePausesTheVouchForTheSubjectsManagersAlone() = testApplication {
        start()
        chain()
        renameClub(pcc, "PC Composite MTB")
        assertNull(client.club(pcc).basic.verifiedBy)
        assertNull(client.club(pcc).basic.verificationPaused, "another viewer sees nothing")
        val paused = client.club(pcc, viewer = alice).basic.verificationPaused.orEmpty().single()
        assertEquals("Park City Composite", paused.verifiedName)
        assertEquals(VerificationSource.VOUCH, paused.source)
        assertEquals(Did(league), paused.via?.did)
        // Verified again, it counts again.
        vouch(league, pcc, "pcmtb.bsky.social", "PC Composite MTB")
        assertEquals(1, client.club(pcc).basic.verifiedBy.orEmpty().size)
    }

    @Test
    fun aChangedKindOrHandlePausesIt() = testApplication {
        start()
        chain()
        setKind(pcc, ClubKind.ORGANIZATION, home = 40.65 to -111.5)
        assertNull(client.club(pcc).basic.verifiedBy)
        assertEquals(OrganizationKind.TEAM, client.club(pcc, viewer = alice).basic.verificationPaused.orEmpty().single().verifiedKind)
        setKind(pcc, OrganizationKind.TEAM, home = 40.65 to -111.5)
        setClubHandle(pcc, "pcc.bsky.social")
        assertNull(client.club(pcc).basic.verifiedBy)
        assertEquals(1, client.club(pcc, viewer = alice).basic.verificationPaused.orEmpty().size)
    }

    @Test
    fun aSubjectThatStopsBeingAnOrganizationShowsNothing() = testApplication {
        start()
        chain()
        setKind(pcc, "club")
        assertNull(client.club(pcc).basic.verifiedBy)
        assertNull(client.club(pcc, viewer = alice).basic.verificationPaused)
    }

    @Test
    fun aRootWithoutADomainOfItsOwnCountsNothing() = testApplication {
        start()
        chain()
        setHandle(nica, Handle.INVALID.value)
        assertNull(client.club(league).basic.verifiedBy)
        assertNull(client.club(pcc).basic.verifiedBy)
    }

    @Test
    fun withoutDepthADelegatesVouchesDoNotCount() = testApplication {
        start()
        chain()
        runBlocking { operations.setVouchTrust(Did(nica), setOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM), depth = 0) }
        assertEquals(1, client.club(league).basic.verifiedBy.orEmpty().size)
        assertNull(client.club(pcc).basic.verifiedBy)
    }

    @Test
    fun aDelegationGoesNoFurtherThanOneLevel() = testApplication {
        start()
        chain()
        // The league lets PCC vouch for teams too, but a delegate grants nothing.
        vouch(league, pcc, "pcmtb.bsky.social", "Park City Composite", mayVouch = listOf(OrganizationKind.TEAM))
        orgClub(idaho, "Boise Composite", "boisemtb.org", OrganizationKind.TEAM, home = 43.6 to -116.2)
        vouch(pcc, idaho, "boisemtb.org", "Boise Composite")
        assertNull(client.club(idaho).basic.verifiedBy)
    }

    @Test
    fun aDelegateMayVouchOnlyForKindsItsGrantAndTheTrustBothAllow() = testApplication {
        start()
        chain()
        orgClub("did:plc:otherleague", "Other League", "otherleague.org", OrganizationKind.LEAGUE)
        vouch(league, "did:plc:otherleague", "otherleague.org", "Other League", kind = OrganizationKind.LEAGUE)
        assertNull(client.club("did:plc:otherleague").basic.verifiedBy, "its grant names teams alone")
    }

    @Test
    fun untrustingTheRootEndsEveryVouchUnderIt() = testApplication {
        start()
        chain()
        runBlocking { operations.untrustVerifier(Did(nica)) }
        assertNull(client.club(league).basic.verifiedBy)
        assertNull(client.club(pcc).basic.verifiedBy)
    }

    @Test
    fun aHiddenClubNameShowsNoVouch() = testApplication {
        start()
        chain()
        orgClub(idaho, "Boise Composite", "boisemtb.org", OrganizationKind.TEAM, metaPublic = false)
        vouch(nica, idaho, "boisemtb.org", "Boise Composite")
        assertNull(client.club(idaho, viewer = alice).basic.verifiedBy)
    }

    @Test
    fun aVerifierOwnedReservationIsOwnedThroughACountedVouch() = testApplication {
        start()
        nicaAccount()
        trustNica()
        reserve("Park City Composite", "did:plc:nobody")
        val id = reserve("Utah League", "did:plc:nobody")
        runBlocking { operations.addOwner(id, ReservationOwner.verifier(Did(nica)), operatorDid) }
        orgClub(league, "Utah League", "utahmtb.org", OrganizationKind.LEAGUE)
        assertEquals("name", client.club(league).basic.nameReserved, "withheld before the vouch")
        vouch(nica, league, "utahmtb.org", "Utah League", kind = OrganizationKind.LEAGUE, relation = VouchRelation.MEMBER)
        val basic = client.club(league).basic
        assertEquals("Utah League", basic.displayName)
        assertNull(basic.nameReserved)
        assertEquals(1, basic.verifiedBy.orEmpty().size, "and its vouch counts by the name it now shows")
        // A reservation NICA doesn't own stays withheld, vouch or not.
        orgClub(pcc, "Park City Composite", "pcmtb.bsky.social", OrganizationKind.TEAM)
        vouch(nica, pcc, "pcmtb.bsky.social", "Park City Composite")
        assertEquals("name", client.club(pcc).basic.nameReserved)
        assertNull(client.club(pcc).basic.verifiedBy)
    }

    @Test
    fun aVerifierOwnedReservationIsOwnedThroughADelegate() = testApplication {
        start()
        val id = reserve("Park City Composite", "did:plc:nobody")
        runBlocking { operations.addOwner(id, ReservationOwner.verifier(Did(nica)), operatorDid) }
        chain()
        val basic = client.club(pcc).basic
        assertEquals("Park City Composite", basic.displayName)
        assertNull(basic.nameReserved)
        vouch(league, pcc, null)
        assertEquals("name", client.club(pcc).basic.nameReserved, "withheld again once the vouch is gone")
    }

    @Test
    fun aBoundaryHoldsAPointInsideItAndNotOutside() {
        val boundary = assertNotNull(Boundary.of(utah.geoJson))
        assertTrue(boundary.holds(GeoPoint(40.65, -111.5)))
        assertFalse(boundary.holds(GeoPoint(43.6, -116.2)))
    }

    private fun renameClub(did: String, name: String) =
        transaction(db) {
            upsertClubRecord(
                SpaceUri.of(Did(did), Nsid.ATGRP_META, "self"),
                Nsid.ATGRP_ABOUT,
                "self",
                json("""{"${'$'}type":"org.atgrp.about","displayName":"$name"}"""),
                now,
            )
        }
}
