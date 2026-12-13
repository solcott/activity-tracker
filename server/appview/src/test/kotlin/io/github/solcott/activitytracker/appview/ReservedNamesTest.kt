package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.TrailStewardViews
import io.github.solcott.activitytracker.appview.api.organizationViewsOf
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.ReservationOwner
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.CheckName
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** Reserved names (identity/reserved-names): who owns one, how a withheld name shows in every view, search, and checkName. */
class ReservedNamesTest : IdentityFixture() {
    private val brand = "did:plc:specialized"
    private val spesh = "did:plc:speshriders"

    private suspend fun HttpClient.search(q: String, viewer: String = alice): List<String> {
        val response = query(SearchActors.method.nsid, "q=${q.encodeURLParameter()}", viewer)
        return decode(response.bodyAsText(), SearchActors.Output.serializer()).actors.map { it.did.value }
    }

    private suspend fun HttpClient.searchClubs(q: String): List<String> {
        // Bob, who is in none of them: search leaves out the viewer's own clubs.
        val response = query(SearchClubs.method.nsid, "q=${q.encodeURLParameter()}", bob)
        return decode(response.bodyAsText(), SearchClubs.Output.serializer()).clubs.map { it.did.value }
    }

    private suspend fun HttpClient.checkName(name: String, subject: String? = null, viewer: String = alice): CheckName.Output {
        val query = "name=${name.encodeURLParameter()}" + subject?.let { "&subject=${it.encodeURLParameter()}" }.orEmpty()
        val response = query(CheckName.method.nsid, query, viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), CheckName.Output.serializer())
    }

    /** [org]'s `actor.organization` naming [club], and [club] naming [org] back: a counted link. */
    private fun link(org: String, club: String) =
        transaction(db) {
            Organizations.insert {
                it[did] = org
                it[kind] = OrganizationKind.TRAIL_ORGANIZATION
                it[clubDid] = club
                it[createdAt] = now
                it[indexedAt] = now
            }
            Clubs.update({ Clubs.did eq club }) { it[orgDid] = org }
        }

    @Test
    fun theOwnersDomainAndItsSubdomainsShowTheName() = testApplication {
        start()
        reserve("Specialized", "specialized.com")
        athlete(brand, "specialized.com", "Specialized")
        athlete(bob, "team.specialized.com", "Specialized")
        athlete(carol, "notspecialized.com", "Specialized")
        assertEquals("Specialized", client.profileOf(brand).displayName)
        assertEquals("Specialized", client.profileOf(bob).displayName)
        assertNull(client.profileOf(carol).displayName, "a domain merely ending in the owner's isn't a subdomain")
        // A domain counts only while it verifies both ways.
        setHandle(brand, "handle.invalid")
        assertNull(client.profileOf(brand).displayName)
    }

    @Test
    fun aListedDidOwnsItWhateverItsHandle() = testApplication {
        start()
        val id = reserve("Specialized")
        athlete(spesh, "spesh-riders.bsky.social", "Specialized")
        assertNull(client.profileOf(spesh).displayName)
        runBlocking { operations.addOwner(id, ReservationOwner.parse(spesh)!!, operatorDid) }
        assertEquals("Specialized", client.profileOf(spesh).displayName, "becoming an owner shows it again at once")
    }

    @Test
    fun aClubLinkedToAnOwnerOwnsIt() = testApplication {
        start()
        reserve("Specialized", "specialized.com")
        athlete(brand, "specialized.com", "Specialized")
        club("did:plc:staff", "Specialized")
        assertEquals("staff.clubs.test", client.clubOf("did:plc:staff").club.basic.displayName)
        link(brand, "did:plc:staff")
        assertEquals("Specialized", client.clubOf("did:plc:staff").club.basic.displayName)
    }

    @Test
    fun aCountedOutsideVerificationAloneOwnsNothing() = testApplication {
        start()
        trust()
        reserve("Specialized", "specialized.com")
        athlete(bob, "specialized-europe.com", "Specialized")
        verify(bob, "specialized-europe.com", "Specialized")
        val profile = client.profileOf(bob)
        assertNull(profile.displayName)
        assertNull(profile.verifiedBy, "a withheld name never matches a verification")
    }

    @Test
    fun spellingsMatchButPartOfANameDoesNot() = testApplication {
        start()
        reserve("Specialized", variants = listOf("Specialized Bicycles"))
        reserve("Patagonia")
        athlete(alice, "alice.test", "S.P.E.C.I.A.L.I.Z.E.D")
        athlete(bob, "bob.test", "Ѕpeciàlized bicycles")
        athlete(carol, "carol.test", "Patagonia Smith")
        assertNull(client.profileOf(alice).displayName)
        assertNull(client.profileOf(bob).displayName)
        assertEquals("Patagonia Smith", client.profileOf(carol).displayName)
    }

    @Test
    fun aWithheldNameShowsAsTheHandleEverywhereAndStaysStored() = testApplication {
        start()
        reserve("Specialized", "specialized.com")
        athlete(spesh, "spesh-riders.bsky.social", "Specialized")
        athlete(alice, "alice.test", "Alice")
        follow(spesh, alice)
        val profile = client.profileOf(spesh)
        assertNull(profile.displayName)
        assertEquals("name", profile.nameReserved)
        // Lists name it by its handle alone.
        val followers = client.query(GetFollowers.method.nsid, "actor=$alice", alice)
        val listed = decode(followers.bodyAsText(), GetFollowers.Output.serializer()).followers.single()
        assertNull(listed.displayName)
        assertEquals("name", listed.nameReserved)
        assertEquals(emptyList(), client.search("specialized"), "search doesn't find it by the withheld name")
        assertEquals(listOf(spesh), client.search("spesh"), "it stays findable by its handle")
        assertEquals(listOf(spesh), client.search(spesh), "and by its DID")
        val stored = transaction(db) { Actors.select(Actors.displayName).where { Actors.did eq spesh }.single()[Actors.displayName] }
        assertEquals("Specialized", stored, "the record is untouched")
    }

    @Test
    fun aBrandLikeHandleIsMarkedAndNotFoundByThatLabel() = testApplication {
        start()
        reserve("Specialized", "specialized.com")
        athlete(bob, "specialized.bsky.social", "Bob")
        val profile = client.profileOf(bob)
        assertEquals("Bob", profile.displayName)
        assertEquals("handle", profile.nameReserved)
        assertEquals(emptyList(), client.search("specialized"))
        assertEquals(listOf(bob), client.search("bob"))
        assertEquals(listOf(bob), client.search("specialized.bsky.social"), "the whole handle still finds it")
    }

    @Test
    fun clubsAndOrganizationsWithholdTheNameToo() = testApplication {
        start()
        reserve("Specialized", "specialized.com")
        club(spesh, "Specialized", memberships = mapOf(alice to listOf(ClubRole.OWNER)))
        setClubHandle(spesh, "spesh-riders.bsky.social")
        val basic = client.clubOf(spesh).club.basic
        assertEquals("spesh-riders.bsky.social", basic.displayName)
        assertEquals("name", basic.nameReserved)
        assertEquals(emptyList(), client.searchClubs("specialized"))
        assertEquals(listOf(spesh), client.searchClubs("spesh"))
        // As trails and other views name it.
        transaction(db) { Clubs.update({ Clubs.did eq spesh }) { it[kind] = ClubKind.ORGANIZATION } }
        val orgs = runBlocking {
            db.tx { organizationViewsOf(listOf(spesh), ClubDomains.ANY, AvatarUrls(""), ClubImageUrls("")) }
        }
        assertNull(orgs.getValue(spesh).displayName)
        assertEquals("name", orgs.getValue(spesh).nameReserved)
        val trailClub = runBlocking {
            TrailStewardViews(db, ClubImageUrls(""), ClubDomains.ANY, clock).run { db.tx { trailClubViews(listOf(spesh)) } }
        }
        assertEquals("spesh-riders.bsky.social", trailClub.getValue(spesh).displayName)
        assertEquals("name", trailClub.getValue(spesh).nameReserved)
    }

    @Test
    fun aPrivateClubsHiddenNameSignalsNothingToANonMember() = testApplication {
        start()
        reserve("Specialized", "specialized.com")
        club(spesh, "Specialized", metaPublic = false, memberships = mapOf(alice to listOf(ClubRole.OWNER)))
        setClubHandle(spesh, "spesh-riders.bsky.social")
        // Bob can't see the name, so nothing tells him it matched a reservation; alice, a member, sees it withheld.
        val stranger = client.clubOf(spesh, viewer = bob).club.basic
        assertEquals("spesh-riders.bsky.social", stranger.displayName)
        assertNull(stranger.nameReserved)
        assertEquals("name", client.clubOf(spesh, viewer = alice).club.basic.nameReserved)
    }

    @Test
    fun anOrganizationAccountsNameIsWithheldInItsOrganizationView() = testApplication {
        start()
        reserve("Specialized", "specialized.com")
        athlete(spesh, "spesh.bsky.social", "Specialized")
        transaction(db) {
            Organizations.insert {
                it[did] = spesh
                it[kind] = OrganizationKind.TRAIL_ORGANIZATION
                it[createdAt] = now
                it[indexedAt] = now
            }
        }
        val view = runBlocking { db.tx { organizationViewsOf(listOf(spesh), ClubDomains.ANY, AvatarUrls(""), ClubImageUrls("")) } }
        assertNull(view.getValue(spesh).displayName)
        val profile = client.profileOf(spesh)
        assertEquals("name", profile.organization?.nameReserved)
    }

    @Test
    fun checkNameTellsOnlyWhetherAndWhichName() = testApplication {
        start()
        reserve("Specialized", "specialized.com", variants = listOf("Specialized Bicycles"))
        athlete(alice, "specialized.com", "Alice")
        athlete(bob, "bob.test", "Bob")
        // For a new club, which owns nothing.
        val reserved = client.checkName("Speciàlized", viewer = bob)
        assertTrue(reserved.reserved)
        assertEquals("Specialized", reserved.name, "the reservation's name as written, even for a variant")
        assertEquals("Specialized", client.checkName("specialized bicycles", viewer = bob).name)
        assertFalse(client.checkName("Bob", viewer = bob).reserved)
        // The owner checking for itself.
        assertFalse(client.checkName("Specialized", subject = alice, viewer = alice).reserved)
        // Another account named as the subject owns nothing, so nothing about its ownership leaks.
        assertTrue(client.checkName("Specialized", subject = alice, viewer = bob).reserved)
        // A club the caller manages, linked to the owner.
        club("did:plc:staff", "Staff", memberships = mapOf(bob to listOf(ClubRole.OWNER)))
        assertTrue(client.checkName("Specialized", subject = "did:plc:staff", viewer = bob).reserved)
        link(alice, "did:plc:staff")
        assertFalse(client.checkName("Specialized", subject = "did:plc:staff", viewer = bob).reserved)
        // Signed out, it answers nothing.
        assertEquals(HttpStatusCode.Unauthorized, client.query(CheckName.method.nsid, "name=x", null).status)
    }

    @Test
    fun ownersAreParsedAsDidsOrDomains() {
        assertEquals(ReservationOwner("domain", "specialized.com"), ReservationOwner.parse("@Specialized.com"))
        assertEquals(ReservationOwner("did", "did:plc:x"), ReservationOwner.parse("did:plc:x"))
        assertNull(ReservationOwner.parse("not a domain"))
        assertEquals(Did("did:plc:x").value, ReservationOwner.parse(" did:plc:x ")?.value)
    }
}
