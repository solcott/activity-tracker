package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.mention
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.dataresult.Outcome
import io.ktor.http.parseQueryString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
    fun creatingAClubNeverChangesTheMembersSpacesPolicy() = runTest {
        repository().create("https://host.test", draft)
        val updates = calls.filter { it.second == "com.atproto.space.updateSpace" }.map { AtJson.parseToJsonElement(it.third).jsonObject }
        assertTrue(updates.none { Nsid.ATGRP_MEMBERS in it.str("space") }, "the host keeps the members space to members")
    }

    @Test
    fun goingPrivateClosesMetaAndTheClubSpaceAndKeepsTheirGrants() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveVisibility(club, ClubVisibility.PRIVATE)
        val updates = calls.filter { it.second == "com.atproto.space.updateSpace" }.map { AtJson.parseToJsonElement(it.third).jsonObject }
        assertEquals(2, updates.size, "meta and the club space; the members space is always members only")
        assertTrue(updates.none { Nsid.ATGRP_MEMBERS in it.str("space") })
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
    fun showingMembersIsWrittenOnTheProfileNeverTheMembersSpace() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft.copy(profile = draft.profile.copy(membersShown = true)))
        val created = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertTrue("\"membersShown\":true" in created)
        calls.clear()

        repository.saveMembersShown(club, shown = false)
        val off = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertFalse("membersShown" in off)
        assertTrue("bafkreicover" in off, "the rest of the profile kept")
        repository.saveMembersShown(club, shown = true)
        val on = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertTrue("\"membersShown\":true" in on)
        assertTrue(calls.none { it.second == "com.atproto.space.updateSpace" }, "no space's policy changes")
        assertTrue(calls.any { it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun theClubsOwnRecordsAreReadAtItsHostAsTheAthlete() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveMembersShown(club, shown = true)
        val read = calls.first { it.second == Nsid.ATGRP_LIST_SPACE_RECORDS }
        assertEquals("host.test", read.first)
        assertTrue("group=${club.value.replace(":", "%3A")}" in read.third, read.third)
        val minted = calls.indexOfFirst { it.second == "com.atproto.server.getServiceAuth" && Nsid.ATGRP_LIST_SPACE_RECORDS in it.third }
        assertTrue(minted in 0..<calls.indexOf(read), "with the athlete's service auth for the host")
        assertTrue(calls.none { it.second == "com.atproto.space.getRecord" }, "the host's getRecord wants a space credential")
    }

    @Test
    fun aPrivateClubNeverShowsItsMembers() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft.copy(metaPublic = false, profile = draft.profile.copy(membersShown = true)))
        val created = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertFalse("membersShown" in created, "not at creation")

        profileMembersShown = true
        calls.clear()
        repository.saveVisibility(club, ClubVisibility.PRIVATE)
        val private = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertFalse("membersShown" in private, "going Private turns it off")
        calls.clear()
        repository.saveVisibility(club, ClubVisibility.PUBLIC)
        val public = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertTrue("\"membersShown\":true" in public, "the stored choice stays while the club stays public")
    }

    @Test
    fun theHostKeepingTheMembersListToMembersIsSaidSo() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        failingWith["com.atproto.space.updateSpace" to ""] = "MembersSpaceFixed"
        assertFailsWith<ClubMembersPrivateException> { repository.saveVisibility(club, ClubVisibility.PUBLIC) }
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
        assertEquals(listOf(Nsid.CLUB_PROFILE), puts("host.test").map { it.first }, "the about, avatar and all, is left as it was")
    }

    /** A club whose about and profile read back as written, and its records as Edit profile read them. */
    private suspend fun edited(): Pair<ClubRepository, ClubProfileEdit> {
        val repository = repository()
        repository.create("https://host.test", draft)
        clubRecords = emptyMap()
        val read = repository.editableProfile(club)
        calls.clear()
        return repository to read
    }

    /** Saves a new name and new sports over [read]. */
    private suspend fun ClubRepository.saveBoth(read: ClubProfileEdit) =
        saveProfile(club, read.about.copy(displayName = "New name"), checkNotNull(read.profile).copy(sports = listOf("run")), null, null)

    @Test
    fun aRefusedProfileLeavesTheNameAlone() = runTest {
        val (repository, read) = edited()
        failingWith["com.atproto.space.putRecord" to Nsid.CLUB_PROFILE] = "InvalidRequest"
        assertFailsWith<XrpcException> { repository.saveBoth(read) }
        assertEquals(read, repository.editableProfile(club))
        assertEquals(listOf(Nsid.CLUB_PROFILE), puts("host.test").map { it.first })
    }

    @Test
    fun aRefusedNamePutsTheProfileBack() = runTest {
        val (repository, read) = edited()
        failingWith["com.atproto.space.putRecord" to Nsid.ATGRP_ABOUT] = "InvalidRequest"
        assertFailsWith<XrpcException> { repository.saveBoth(read) }
        assertEquals(read, repository.editableProfile(club), "no half of the edit stays")
        failingWith.clear()
        repository.saveBoth(read)
        val saved = repository.editableProfile(club)
        assertEquals("New name" to listOf("run"), saved.about.displayName to saved.profile?.sports, "saving again saves it all")
    }

    @Test
    fun aRefusedNameTakesAFirstProfileAwayAgain() = runTest {
        val (repository, read) = edited()
        clubRecords = mapOf(Nsid.CLUB_PROFILE to null)
        failingWith["com.atproto.space.putRecord" to Nsid.ATGRP_ABOUT] = "InvalidRequest"
        assertFailsWith<XrpcException> { repository.saveBoth(read) }
        assertEquals(null, repository.editableProfile(club).profile)
    }

    @Test
    fun aSaveWhoseAnswerIsLostIsStillSaved() = runTest {
        val (repository, read) = edited()
        answersLost += Nsid.ATGRP_ABOUT
        repository.saveBoth(read)
        val saved = repository.editableProfile(club)
        assertEquals("New name" to listOf("run"), saved.about.displayName to saved.profile?.sports)
    }

    @Test
    fun leavingBetweenTheTwoWritesStillSavesBoth() = runTest {
        val (repository, read) = edited()
        val save = launch(start = CoroutineStart.LAZY) { repository.saveBoth(read) }
        onPut = { if (it == Nsid.CLUB_PROFILE) save.cancel() }
        save.join()
        assertTrue(save.isCancelled)
        val saved = repository.editableProfile(club)
        assertEquals("New name" to listOf("run"), saved.about.displayName to saved.profile?.sports)
    }

    private val led = FacetedText("Rides led by @bob.test", listOf(mention(13, 22)))

    private suspend fun ClubRepository.describe(read: ClubProfileEdit, description: FacetedText) {
        val edit = read.describedAs(description)
        saveProfile(club, edit.about, checkNotNull(edit.profile), avatar = null, cover = null)
    }

    @Test
    fun aDescriptionsMentionsAreSavedBesideItWithItsHash() = runTest {
        val (repository, read) = edited()
        repository.describe(read, FacetedText("  Rides led by @bob.test ", listOf(mention(15, 24))))
        val saved = repository.editableProfile(club)
        assertEquals(led, saved.description(), "on their words, the blanks around them gone")
        // printf 'Rides led by @bob.test' | shasum -a 256
        assertEquals("c4b7b895c0824b291caf2035fc33127dc34df5e680c7e42bd21a1a3f658a0817", saved.profile?.descriptionSha256)
        assertFalse("acets" in checkNotNull(clubRecords?.get(Nsid.ATGRP_ABOUT)), "the group's own record gains nothing")
        calls.clear()
        repository.describe(saved, checkNotNull(saved.description()))
        assertEquals(emptyList(), puts("host.test"), "nothing changed, nothing written")
        repository.describe(saved, FacetedText("Dusk rides"))
        val plain = repository.editableProfile(club)
        assertEquals(FacetedText("Dusk rides"), plain.description())
        assertNull(plain.profile?.descriptionSha256)
    }

    @Test
    fun anotherAppsDescriptionHasNoMentionsUntilTheWordsAreBack() = runTest {
        val (repository, read) = edited()
        repository.describe(read, led)
        val ours = repository.editableProfile(club)
        repository.setAbout(club, ours.about.copy(description = "Rides led by @fay.test"))
        assertEquals(FacetedText("Rides led by @fay.test"), repository.editableProfile(club).description())
        repository.setAbout(club, ours.about.copy(displayName = "Lone Peak"))
        assertEquals(led, repository.editableProfile(club).description())
    }

    @Test
    fun aRefusedDescriptionLeavesTheEarlierOneWithItsMentions() = runTest {
        val (repository, read) = edited()
        repository.describe(read, led)
        val before = repository.editableProfile(club)
        failingWith["com.atproto.space.putRecord" to Nsid.ATGRP_ABOUT] = "InvalidRequest"
        assertFailsWith<XrpcException> { repository.describe(before, FacetedText("Ask @bob.test", listOf(mention(4, 13)))) }
        assertEquals(before, repository.editableProfile(club))
    }

    @Test
    fun theProfilesOtherSettingsKeepTheDescriptionsMentions() = runTest {
        val (repository, read) = edited()
        repository.describe(read, led)
        repository.saveVisibility(club, ClubVisibility.UNLISTED)
        repository.saveMembersShown(club, true)
        val saved = repository.editableProfile(club)
        assertEquals(true to true, saved.profile?.unlisted to saved.profile?.membersShown)
        assertEquals(led, saved.description())
    }

    @Test
    fun aDescriptionAsksWhomToMentionInItsClubOrInNoneYet() = runTest {
        val repository = repository()
        appViewAnswers[GetMentionSuggestions.NSID] = """{"people":[],"places":[]}"""
        repository.mentionSuggestions(club, "wa")
        repository.mentionSuggestions(null, "wa")
        val asked = calls.filter { it.second == GetMentionSuggestions.NSID }.map { parseQueryString(it.third) }
        assertEquals(listOf(club.value, null), asked.map { it["club"] })
        assertEquals(setOf(listOf("wa", "description")), asked.map { listOf(it["q"], it["clubText"]) }.toSet())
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
    fun aJoinRequestNamesTheRequesterByTheirProfile() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        joinRequests = requestsFrom(bob.did.value)
        appViewAnswers[Nsid.ACTOR_GET_PROFILE] = """{"did":"${bob.did.value}","handle":"bob.test","displayName":"Bob"}"""
        assertEquals(listOf(bob), repository.joinRequestViews(club).map { it.requester })
    }

    @Test
    fun aJoinRequestTheAppViewCannotNameShowsAVerifiedHandleOrNoneButNeverADid() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val nobody = Did("did:plc:nobody")
        joinRequests = requestsFrom(bob.did.value, nobody.value)
        wellKnownDids["bob.test"] = bob.did.value
        appViewErrors[Nsid.ACTOR_GET_PROFILE] = "ProfileNotFound"
        val requesters = repository.joinRequestViews(club).map { it.requester }
        assertEquals(listOf(bob.copy(displayName = null), ProfileViewBasic(did = nobody, handle = Handle.INVALID)), requesters)
        // Approving still acts on the account itself.
        calls.clear()
        repository.approve(club, requesters.last().did)
        assertTrue(calls.any { it.first == "host.test" && nobody.value in it.third })
    }

    private fun requestsFrom(vararg dids: String) =
        dids.withIndex().joinToString(",", """{"requests":[""", "]}") { (day, did) ->
            """{"member":"$did","createdAt":"2026-12-0${day + 1}T10:00:00Z"}"""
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
