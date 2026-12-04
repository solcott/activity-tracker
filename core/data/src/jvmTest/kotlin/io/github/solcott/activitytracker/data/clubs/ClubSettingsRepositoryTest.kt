package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.dataresult.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Loading a club, managing it as the club, and its sessions (clubs/club-page "Managing a club", clubs/club-hosting). */
class ClubSettingsRepositoryTest : ClubRepositoryFixture() {
    @Test
    fun aClubTheAppViewDoesNotKnowIsNotifiedThenLoaded() = runTest {
        val loaded = repository().clubOutcome(club.value).first { it !is Outcome.Loading }
        assertEquals("Lone Peak Riders", assertIs<Outcome.Data<ClubView>>(loaded).data.basic.displayName)
        assertTrue(calls.any { it.first == "appview.test" && it.second == Nsid.CLUB_NOTIFY_CLUB && club.value in it.third })
    }

    @Test
    fun aClubTheAppViewStillCannotReadLoadsAsUnavailable() = runTest {
        notifyIndexes = false
        val loaded = repository().clubOutcome(club.value).first { it !is Outcome.Loading }
        val basic = assertIs<Outcome.Data<ClubView>>(loaded).data.basic
        assertEquals(ClubAccess.UNAVAILABLE, basic.access)
        assertEquals(club, basic.did)
    }

    @Test
    fun aNameThatIsNoAccountStaysNotFound() = runTest {
        val loaded = repository().clubOutcome("nobody.example").first { it !is Outcome.Loading }
        assertIs<Outcome.Error>(loaded)
        assertTrue(calls.none { it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun turningAppAccessBackOnInAnOpenClubGivesTheAppViewItsRole() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveAppAccess(club, on = true, joinPolicy = JoinPolicy.OPEN)

        val configs = calls.filter { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIG in it.third }.map { it.third }
        assertEquals(2, configs.size, "approval while the AppView asks, then open again")
        assertTrue("\"approval\"" in configs.first())
        assertTrue("\"open\"" in configs.last())
        val notify = calls.single { it.second == Nsid.CLUB_NOTIFY_CLUB }.third
        assertTrue("\"join\":true" in notify, "asks the AppView to join again")
        val minted = calls.indexOfFirst { it.second == "com.atproto.server.getServiceAuth" && "club.notifyClub" in it.third }
        assertEquals("host.test", calls.getOrNull(minted)?.first, "the club mints the notice's service auth at its own host")
        assertTrue(minted < calls.indexOfFirst { it.second == Nsid.CLUB_NOTIFY_CLUB })
        val appMembership = calls.last { it.second == "com.atproto.space.putRecord" && appView in it.third }.third
        assertTrue("\"app\"" in appMembership)
    }

    @Test
    fun showingMembersToAnyoneKeepsTheMembersSpacesGrants() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveMembersPublic(club, true)
        val updates = calls.filter { it.second == "com.atproto.space.updateSpace" }.map { AtJson.parseToJsonElement(it.third).jsonObject }
        assertEquals(2, updates.size, "the members space, then the discussion space with it")
        assertTrue(Nsid.SPACE_CLUB_DISCUSSION in updates.last().str("space"))
        val update = updates.first()
        assertTrue(Nsid.ATGRP_MEMBERS in update.str("space"))
        val policy = update.getValue("policy").jsonObject
        assertEquals("true", policy.getValue("publicRead").toString())
        assertEquals(1, policy.getValue("grants").jsonArray.size, "the host's grants kept, not replaced")
    }

    @Test
    fun goingPrivateClosesBothSpacesAndKeepsTheirGrants() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveVisibility(club, ClubVisibility.PRIVATE)
        val updates = calls.filter { it.second == "com.atproto.space.updateSpace" }.map { AtJson.parseToJsonElement(it.third).jsonObject }
        assertEquals(4, updates.size, "meta, the club space, the members space and the discussion space")
        assertTrue(Nsid.ATGRP_MEMBERS in updates[2].str("space"), "members shown to no one outside")
        assertTrue(Nsid.SPACE_CLUB_DISCUSSION in updates.last().str("space"), "nor their discussions")
        updates.forEach { update ->
            val policy = update.getValue("policy").jsonObject
            assertNull(policy["publicRead"], "no longer read by anyone")
            assertEquals(1, policy.getValue("grants").jsonArray.size, "the host's grants kept")
        }
        val profile = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertFalse("\"unlisted\":true" in profile)
        assertTrue(calls.any { it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun aNonceRetryAsksForANewServiceAuthToken() = runTest {
        provisionNeedsNonce = true
        repository().create("https://host.test", draft)
        assertEquals(2, calls.count { it.second == "org.atgrp.internal.provisionGroup" })
        val minted = calls.count { it.second == "com.atproto.server.getServiceAuth" && "internal.provisionGroup" in it.third }
        assertEquals(2, minted, "one token per attempt, since the host may take each once")
    }

    @Test
    fun savingTheNameKeepsTheClubsAvatar() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val view = repository.club(club.value)
        calls.clear()
        repository.saveAbout(club, view, " New name ", "")
        val about = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_ABOUT in it.third }.third
        assertTrue("bafkreiavatar" in about, "the avatar kept")
        assertTrue("\"New name\"" in about)
    }

    @Test
    fun anEditedProfileKeepsItsPhotosUnlessReplaced() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val read = repository.editableProfile(club)
        assertEquals("bafkreiavatar", read.about.avatar?.ref?.link)
        calls.clear()
        repository.saveProfile(club, read.about, read.profile!!.copy(sports = listOf("run")), avatar = null, cover = byteArrayOf(1))
        val profile = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertTrue("bafkreiclubphoto" in profile, "the new cover")
        assertTrue("\"run\"" in profile)
        val about = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_ABOUT in it.third }.third
        assertTrue("bafkreiavatar" in about, "the avatar kept")
    }

    @Test
    fun aClubSessionGoesOnlyOnceTheHostRefusesIt() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        assertTrue(repository.canActAs(club))
        // The AppView may not list a new role yet: the host still takes the session, so it stays.
        repository.dropSessionIfSteppedDown(club, listOf(ClubRole.MEMBER))
        assertTrue(repository.canActAs(club))
        // Made a plain member elsewhere: the host refuses it, and this device forgets it.
        joinRequestsForbidden = true
        repository.dropSessionIfSteppedDown(club, listOf(ClubRole.MEMBER))
        assertFalse(repository.canActAs(club))
    }

    @Test
    fun aSessionFromBeforeClubsMustSignInAgain() = runTest {
        assertFalse(repository().needsSignIn)
        assertTrue(repository(scope = "atproto transition:generic").needsSignIn)
        // A PDS may grant the participation set's own scopes in its place.
        assertFalse(repository(scope = "atproto rpc:org.atgrp.requestJoin?aud=*").needsSignIn)
    }

    @Test fun newClubsTakeTheHostsHandleDomain() = runTest { assertEquals(".clubs.test", repository().clubHandleDomain()) }

    @Test
    fun placesAreAskedOfTheAppViewNeverAGeocoder() = runTest {
        val places = repository().searchPlaces("  draper ").places
        assertEquals(listOf("Draper, Utah"), places.map { it.name })
        val asked = calls.single { it.second == Nsid.PLACE_SEARCH_PLACES }
        assertEquals("appview.test", asked.first)
        assertTrue("q=draper" in asked.third, asked.third)
    }
}
