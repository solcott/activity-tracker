package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.VouchViews
import io.github.solcott.activitytracker.appview.api.organizationViewsOf
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.GetOwnVouches
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.SearchVouchable
import io.github.solcott.activitytracker.lexicon.app.VouchRefusal
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.update

/** The vouch queries (clubs/delegated-verification): `getVouched`, `getOwnVouches`, `searchVouchable` and the counts on views. */
class VouchQueriesTest : VouchFixture() {
    private val wasatch = "did:plc:wasatchteam"

    private suspend fun HttpClient.vouched(actor: String, viewer: String? = bob, relation: String? = null): GetVouched.Output {
        val query = "actor=${actor.encodeURLParameter()}" + relation?.let { "&relation=$it" }.orEmpty()
        val response = query(GetVouched.method.nsid, query, viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetVouched.Output.serializer())
    }

    private suspend fun HttpClient.own(asDid: String?, viewer: String = alice): GetOwnVouches.Output {
        val response = query(GetOwnVouches.method.nsid, asDid?.let { "as=${it.encodeURLParameter()}" }.orEmpty(), viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetOwnVouches.Output.serializer())
    }

    private suspend fun HttpClient.searchVouchable(q: String, asDid: String = league): SearchVouchable.Output {
        val response = query(SearchVouchable.method.nsid, "q=${q.encodeURLParameter()}&as=${asDid.encodeURLParameter()}", alice)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), SearchVouchable.Output.serializer())
    }

    @Test
    fun aLeagueListsTheOrganizationsItsCountedVouchesCover() = testApplication {
        start()
        chain(region = utah)
        orgClub("did:plc:alta", "Alta Composite", "altamtb.org", OrganizationKind.TEAM, home = 40.58 to -111.64)
        orgClub(idaho, "Boise Composite", "boisemtb.org", OrganizationKind.TEAM, home = 43.6 to -116.2)
        vouch(league, "did:plc:alta", "altamtb.org", "Alta Composite")
        vouch(league, idaho, "boisemtb.org", "Boise Composite")
        val listed = client.vouched(league)
        assertEquals(listOf("Alta Composite", "Park City Composite"), listed.organizations.map { it.organization.displayName })
        assertEquals(VouchRelation.TEAM, listed.organizations.first().relation)
        assertEquals(true, listed.organizations.first().isClub)
        assertEquals(VouchedCount(2, relation = VouchRelation.TEAM), client.clubOf(league, bob).club.vouched)
        assertEquals(emptyList(), client.vouched(league, relation = VouchRelation.MEMBER).organizations)
        assertNull(client.clubOf(pcc, bob).club.vouched, "nothing vouched, no tab")
    }

    @Test
    fun getVouchedAnswersOnlyForAnAccountOrClubServedToTheViewer() = testApplication {
        start()
        chain()
        suspend fun refused(actor: String, viewer: String?): String {
            val response = client.query(GetVouched.method.nsid, "actor=${actor.encodeURLParameter()}", viewer)
            return "${response.status.value} ${response.bodyAsText()}"
        }
        assertEquals(listOf(Did(league)), client.vouched(nica, viewer = null).organizations.map { it.organization.did })
        commit(nica, Nsid.ACTOR_PROFILE, "self", """{"displayName":"NICA","hideWhenSignedOut":true}""")
        assertTrue("ActorNotFound" in refused(nica, null), "signed out, an opted-out account isn't served")
        assertEquals(1, client.vouched(nica, viewer = bob).organizations.size)
        label(nica, "!takedown")
        assertTrue("ActorNotFound" in refused(nica, bob))
        assertEquals(1, client.vouched(league).organizations.size)
        label(league, "!takedown")
        assertTrue("ActorNotFound" in refused(league, bob))
    }

    @Test
    fun getVouchedPages() = testApplication {
        start()
        chain()
        orgClub("did:plc:alta", "Alta Composite", "altamtb.org", OrganizationKind.TEAM)
        vouch(league, "did:plc:alta", "altamtb.org", "Alta Composite")
        val first = decode(client.query(GetVouched.method.nsid, "actor=$league&limit=1", bob).bodyAsText(), GetVouched.Output.serializer())
        assertEquals("Alta Composite", first.organizations.single().organization.displayName)
        val second =
            decode(
                client.query(GetVouched.method.nsid, "actor=$league&limit=1&cursor=${first.cursor}", bob).bodyAsText(),
                GetVouched.Output.serializer(),
            )
        assertEquals("Park City Composite", second.organizations.single().organization.displayName)
        assertNull(second.cursor, "the last page is exactly full: no cursor to an empty page")
    }

    @Test
    fun getOwnVouchesHandsNoCursorPastAnExactlyFullLastPage() = testApplication {
        start()
        chain()
        val response = client.query(GetOwnVouches.method.nsid, "as=${league.encodeURLParameter()}&limit=1", alice)
        val page = decode(response.bodyAsText(), GetOwnVouches.Output.serializer())
        assertEquals(1, page.vouches.size)
        assertNull(page.cursor, "one vouch, a page of one: no cursor to an empty page")
    }

    @Test
    fun anOrganizationAccountCarriesItsCountOnItsProfile() = testApplication {
        start()
        chain()
        assertEquals(VouchedCount(1, relation = VouchRelation.MEMBER), client.profileOf(nica, bob).organization?.vouched)
        assertEquals(listOf(Did(league)), client.vouched(nica).organizations.map { it.organization.did })
    }

    @Test
    fun blocksBetweenTheViewerAndAListedOrganizationApply() = testApplication {
        start()
        chain()
        athlete(bob, "bob.test", "Bob")
        commit(
            bob,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kblk1",
            """{"${'$'}type":"${Nsid.BSKY_GRAPH_BLOCK}","subject":"$league","createdAt":"2026-11-01T00:00:00Z"}""",
        )
        assertEquals(emptyList(), client.vouched(nica, viewer = bob).organizations)
        assertEquals(1, client.vouched(nica, viewer = carol).organizations.size)
    }

    /** [blocker]'s Bluesky block of [subject]. */
    private fun block(blocker: String, subject: String) =
        commit(
            blocker,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kblk2",
            """{"${'$'}type":"${Nsid.BSKY_GRAPH_BLOCK}","subject":"$subject","createdAt":"2026-11-01T00:00:00Z"}""",
        )

    @Test
    fun anOrganizationAccountTheViewerBlocksStillAnswersAsItsProfileDoes() = testApplication {
        start()
        chain()
        athlete(bob, "bob.test", "Bob")
        block(bob, nica)
        assertEquals(1, client.vouched(nica, viewer = bob).organizations.size, "the viewer's own block doesn't hide the page")
    }

    @Test
    fun anOrganizationAccountThatBlocksTheViewerAnswersAsUnknown() = testApplication {
        start()
        chain()
        athlete(bob, "bob.test", "Bob")
        block(nica, bob)
        val response = client.query(GetVouched.method.nsid, "actor=${nica.encodeURLParameter()}", bob)
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue("ActorNotFound" in response.bodyAsText())
    }

    @Test
    fun aHiddenOrganizationAccountIsNotListedInTheSearch() = testApplication {
        start()
        chain()
        orgAccount(wasatch, "wasatchteam.org", "Wasatch Team", OrganizationKind.TEAM)
        assertEquals(listOf(wasatch), client.searchVouchable("wasatch").organizations.map { it.organization.did.value })
        label(wasatch, "!hide")
        assertEquals(emptyList(), client.searchVouchable("wasatch").organizations)
    }

    @Test
    fun aVerifierSeesEachVouchsStatusAndItsScope() = testApplication {
        start()
        chain(region = utah)
        orgClub(idaho, "Boise Composite", "boisemtb.org", OrganizationKind.TEAM, home = 43.6 to -116.2)
        vouch(league, idaho, "boisemtb.org", "Boise Composite", at = "2026-03-04T10:00:00Z")
        val own = client.own(league)
        assertEquals(listOf(VouchStatus.OUTSIDE_REGION, VouchStatus.COUNTED), own.vouches.map { it.status }, "newest first")
        val scope = own.scope!!
        assertEquals(Did(nica), scope.root)
        assertEquals("NICA", scope.rootName)
        assertEquals(listOf(OrganizationKind.TEAM), scope.kinds)
        assertEquals("Utah", scope.regionName)
        assertNull(scope.delegateKinds, "a delegate delegates nothing")
        // NICA's own list, as its account: a root with depth 1 may let the league vouch for its kinds.
        val root = runBlocking {
            VouchViews(db, ClubDomains.ANY, AvatarUrls(""), ClubImageUrls("")).ownVouches(Did(nica), GetOwnVouches.Params())
        }
        assertEquals(listOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM), root.scope?.delegateKinds)
        assertEquals(listOf(OrganizationKind.TEAM), root.vouches.single().mayVouch)
    }

    @Test
    fun aRenamedSubjectShowsWhatChanged() = testApplication {
        start()
        chain()
        setClubHandle(pcc, "pcc.bsky.social")
        val vouch = client.own(league).vouches.single()
        assertEquals(VouchStatus.HANDLE_CHANGED, vouch.status)
        assertEquals("pcc.bsky.social", vouch.handle.value)
        assertEquals("pcmtb.bsky.social", vouch.vouchedHandle.value)
    }

    @Test
    fun onlyTheClubsOwnersAndAdminsReadItsVouches() = testApplication {
        start()
        chain()
        val response = client.query(GetOwnVouches.method.nsid, "as=${league.encodeURLParameter()}", bob)
        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals(emptyList(), client.own(null, viewer = bob).vouches, "an athlete's own list is empty")
        assertNull(client.own(null, viewer = bob).scope)
    }

    @Test
    fun searchDimsWhatTheVerifierMayNotVouchFor() = testApplication {
        start()
        chain(region = utah)
        orgClub(idaho, "Boise Composite", "boisemtb.org", OrganizationKind.TEAM, home = 43.6 to -116.2)
        orgClub("did:plc:cotrails", "Composite Trails", "cotrails.org", ClubKind.ORGANIZATION, home = 40.7 to -111.8)
        athlete(carol, "composite-rider.test", "Composite Rider")
        val found = client.searchVouchable("composite").organizations.associateBy { it.organization.did.value }
        assertEquals(setOf(pcc, idaho, "did:plc:cotrails"), found.keys, "athletes are never listed")
        assertEquals(true, found.getValue(pcc).allowed)
        assertEquals("Park City Composite", found.getValue(pcc).name)
        assertEquals(VouchRefusal.OUTSIDE_REGION, found.getValue(idaho).reason)
        assertEquals(VouchRefusal.KIND, found.getValue("did:plc:cotrails").reason)
        assertEquals(VouchRefusal.SELF, client.searchVouchable("utah").organizations.single().reason)
    }

    /** [did]'s account goes inactive, as its PDS's `#account` event would leave it. */
    private fun deactivate(did: String) = runBlocking { db.tx { Actors.update({ Actors.did eq did }) { it[status] = "deactivated" } } }

    @Test
    fun anotherAccount_sStatusKeepsAnOrganizationAccountFindable() = testApplication {
        start()
        chain()
        orgAccount(wasatch, "wasatchteam.org", "Wasatch Team", OrganizationKind.TEAM)
        athlete(carol, "carol.test", "Carol")
        deactivate(carol)
        // Both reads judge each account by its own `actors` row, not by whether any account is inactive.
        assertEquals(listOf(wasatch), client.searchVouchable("wasatch").organizations.map { it.organization.did.value })
        deactivate(wasatch)
        assertEquals(emptyList(), client.searchVouchable("wasatch").organizations)
    }

    @Test
    fun anOrganizationViewNamesAnAccountWhileItsOwnAccountIsServed() {
        orgAccount(wasatch, "wasatchteam.org", "Wasatch Team", OrganizationKind.TEAM)
        athlete(carol, "carol.test", "Carol")
        fun views() = runBlocking {
            db.tx { organizationViewsOf(listOf(wasatch), ClubDomains.ANY, AvatarUrls(""), ClubImageUrls("")).keys }
        }
        deactivate(carol)
        assertEquals(setOf(wasatch), views(), "another account's status changes nothing")
        deactivate(wasatch)
        assertEquals(emptySet(), views())
    }

    @Test
    fun aTakenDownClubIsNamedNowhereAsAnOrganization() = testApplication {
        start()
        chain()
        assertEquals(listOf(pcc), client.vouched(league).organizations.map { it.organization.did.value })
        assertEquals(listOf(pcc), client.searchVouchable("park city").organizations.map { it.organization.did.value })
        label(pcc, "!takedown")
        assertEquals(emptyList(), client.vouched(league).organizations)
        assertEquals(emptyList(), client.searchVouchable("park city").organizations)
        assertEquals(
            emptySet(),
            runBlocking { db.tx { organizationViewsOf(listOf(pcc), ClubDomains.ANY, AvatarUrls(""), ClubImageUrls("")).keys } },
        )
    }

    @Test
    fun anOrganizationThatMayVouchForNothingFindsNothing() = testApplication {
        start()
        chain()
        assertEquals(emptyList(), client.searchVouchable("league", asDid = pcc).organizations)
    }

    @Test
    fun aReservedNameIsRefusedUnlessTheRootOwnsIt() = testApplication {
        start()
        chain()
        orgClub("did:plc:spesh", "Specialized Composite", "speshmtb.org", OrganizationKind.TEAM)
        reserve("Specialized Composite", "specialized.com")
        val refused = client.searchVouchable("specialized").organizations.single()
        assertEquals(VouchRefusal.NAME_RESERVED, refused.reason)
        val id = reserve("Deer Valley Composite", "did:plc:nobody")
        runBlockingOwner(id)
        orgClub("did:plc:dv", "Deer Valley Composite", "dvmtb.org", OrganizationKind.TEAM)
        val owned = client.searchVouchable("deer valley").organizations.single()
        assertEquals(true, owned.allowed)
        assertEquals("Deer Valley Composite", owned.name)
    }

    private fun runBlockingOwner(id: Long) = runBlocking {
        operations.addOwner(id, io.github.solcott.activitytracker.appview.identity.ReservationOwner.verifier(Did(nica)), operatorDid)
    }
}
