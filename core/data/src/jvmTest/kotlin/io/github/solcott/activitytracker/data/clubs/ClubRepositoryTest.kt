package io.github.solcott.activitytracker.data.clubs

import app.cash.turbine.test
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetInboxes
import io.github.solcott.activitytracker.lexicon.app.NotifyInbox
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.dataresult.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Creating, joining, leaving and inviting (clubs/club-hosting, clubs/club-membership, clubs/club-invites). */
class ClubRepositoryTest : ClubRepositoryFixture() {
    @Test
    fun createBuildsTheOwnerTierAdmitsTheAppViewAndConfirms() = runTest {
        val repository = repository()
        assertEquals(club, repository.create("https://host.test", draft))

        val provision = AtJson.parseToJsonElement(calls.single { it.second == "org.atgrp.internal.provisionGroup" }.third).jsonObject
        assertEquals(JoinPolicy.APPROVAL, provision.str("joinPolicy"), "approval first, so the AppView can ask")
        assertEquals(AppScopes.CLUB_SCOPE, provision.str("scope"))
        assertTrue(sessions.has(club))

        val roles = puts("host.test").filter { it.first == Nsid.ATGRP_ROLE }.map { it.second }
        assertEquals(listOf(ClubRole.OWNER, ClubRole.MODERATOR, ClubRole.APP, ClubRole.ADMIN), roles, "admin narrowed last")
        val moderator =
            calls
                .filter { it.second == "com.atproto.space.putRecord" }
                .map { AtJson.parseToJsonElement(it.third).jsonObject }
                .single { it.str("collection") == Nsid.ATGRP_ROLE && it.str("rkey") == ClubRole.MODERATOR }
        assertEquals(
            listOf(AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE),
            moderator.getValue("record").jsonObject.getValue("permissions").jsonArray.map { it.jsonPrimitive.content },
            "moderators approve, deny and invite as well as moderate",
        )
        val memberships = puts("host.test").filter { it.first == Nsid.ATGRP_MEMBERSHIP }.map { it.second }
        assertEquals(listOf(alice.value, appView), memberships, "the creator as owner, then the AppView admitted")
        val appMembership =
            calls
                .last { it.second == "com.atproto.space.putRecord" && appView in it.third }
                .third
                .let { AtJson.parseToJsonElement(it).jsonObject }
        assertEquals(
            listOf("app", "member"),
            appMembership.getValue("record").jsonObject.getValue("roles").jsonArray.map { it.jsonPrimitive.content },
        )

        assertTrue(Nsid.CLUB_PROFILE to "self" in puts("host.test"))
        val config = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIG in it.third }.third
        assertTrue("\"invite\"" in config, "the chosen policy once the AppView is in")
        // The creator's own half, on their own PDS, and the AppView told.
        assertEquals(listOf(Nsid.ATGRP_CONFIRMATION to "self"), puts("pds.test"))
        assertTrue(calls.any { it.first == "appview.test" && it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun photosAreUploadedAsTheClubAndNamedByItsRecords() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft.copy(avatar = byteArrayOf(1, 2, 3), cover = byteArrayOf(4, 5, 6)))
        val uploads = calls.filter { it.second == "com.atproto.repo.uploadBlob" }
        assertEquals(listOf("host.test", "host.test"), uploads.map { it.first }, "both uploaded to the club's host")
        val about = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_ABOUT in it.third }.third
        assertTrue("bafkreiclubphoto" in about, about)
        val profile = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertTrue("\"cover\"" in profile && "bafkreiclubphoto" in profile, profile)
    }

    @Test
    fun aSessionFromBeforePhotosIsAskedToSignInAgainAndKept() = runTest {
        provisionScope = AppScopes.CLUB_SCOPE.replace(" ${AppScopes.CLUB_PHOTO_SCOPE}", "")
        val repository = repository()
        repository.create("https://host.test", draft)
        assertFalse(repository.canUploadPhotos(club))
        val read = repository.editableProfile(club)
        calls.clear()
        assertFailsWith<ClubPhotosScopeMissingException> {
            repository.saveProfile(club, read.about, read.profile!!, avatar = byteArrayOf(1), cover = null)
        }
        assertTrue(calls.none { it.second == "com.atproto.repo.uploadBlob" }, "refused before the host is asked")
        assertTrue(sessions.has(club))
    }

    @Test
    fun aStewardRoleFromBeforePhotosGetsThemOnce() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        suspend fun written(role: String?): List<String> {
            stewardRole = role
            calls.clear()
            repository.letStewardsUpload(club)
            return calls.filter { it.second == "com.atproto.space.putRecord" }.map { it.third }
        }
        val before = written("""{"${'$'}type":"org.atgrp.role","displayName":"Trail crew"}""").single()
        assertTrue("Trail crew" in before && AppScopes.CLUB_PHOTO_SCOPE in before, before)
        assertEquals(emptyList(), written("""{"${'$'}type":"org.atgrp.role","permissions":["${AppScopes.CLUB_PHOTO_SCOPE}"]}"""))
        assertEquals(emptyList(), written(null), "no role to change")
    }

    @Test
    fun turningTrailsOnGivesStewardsPhotosOnlyFromASessionThatHasThem() = runTest {
        suspend fun stewardRoleFrom(scope: String): String {
            provisionScope = scope
            val repository = repository()
            repository.create("https://host.test", draft)
            calls.clear()
            repository.turnOnTrails(club)
            return calls.first { it.second == "com.atproto.space.putRecord" }.third
        }
        assertTrue(AppScopes.CLUB_PHOTO_SCOPE in stewardRoleFrom(AppScopes.CLUB_SCOPE))
        val old = AppScopes.CLUB_SCOPE.replace(" ${AppScopes.CLUB_PHOTO_SCOPE}", "")
        assertFalse(AppScopes.CLUB_PHOTO_SCOPE in stewardRoleFrom(old))
    }

    @Test
    fun aFailedCreateRetriesTheSameClub() = runTest {
        val repository = repository()
        failing += "com.atproto.space.putRecord" to Nsid.CLUB_PROFILE
        assertFailsWith<XrpcException> { repository.create("https://host.test", draft) }

        failing.clear()
        assertEquals(club, repository.create("https://host.test", draft))
        assertEquals(1, calls.count { it.second == "org.atgrp.internal.provisionGroup" }, "never a second club")
        assertTrue(Nsid.CLUB_PROFILE to "self" in puts("host.test"))
    }

    /** The descriptions written to the club's about, in order. */
    private fun aboutsWritten(): List<String?> =
        calls
            .filter { it.second == "com.atproto.space.putRecord" }
            .map { AtJson.parseToJsonElement(it.third).jsonObject }
            .filter { it.str("collection") == Nsid.ATGRP_ABOUT }
            .map { it.getValue("record").jsonObject["description"]?.jsonPrimitive?.content }

    @Test
    fun aDescriptionLongerThanTheHostTakesIsWrittenWhole() = runTest {
        val long = "\uD83D\uDEB5".repeat(1_900) + "Ask @bob.test"
        repository().create("https://host.test", draft.copy(about = draft.about.copy(description = long)))
        assertEquals(listOf<String?>(long), aboutsWritten())
    }

    @Test
    fun aRetryWritesTheDescriptionAsItReadsNow() = runTest {
        val repository = repository()
        failing += "com.atproto.space.putRecord" to Nsid.CLUB_PROFILE
        assertFailsWith<XrpcException> { repository.create("https://host.test", draft) }

        failing.clear()
        repository.create("https://host.test", draft.copy(about = draft.about.copy(description = "Dusk rides")))
        assertEquals(listOf<String?>("Dawn rides", "Dusk rides"), aboutsWritten())
    }

    @Test
    fun aRetryWritesTheDescriptionThatWasNeverTaken() = runTest {
        val repository = repository()
        failing += "com.atproto.space.putRecord" to Nsid.ATGRP_ABOUT
        assertFailsWith<XrpcException> { repository.create("https://host.test", draft) }

        failing.clear()
        calls.clear()
        repository.create("https://host.test", draft)
        assertEquals(listOf<String?>("Dawn rides"), aboutsWritten())
    }

    @Test
    fun aHostThatHasntAdmittedTheAthleteSaysSoAndMakesNothing() = runTest {
        val repository = repository()
        failingWith["org.atgrp.internal.provisionGroup" to ""] = "NotAllowed"
        assertFailsWith<ClubHostClosedException> { repository.create("https://host.test", draft) }
        assertTrue(calls.none { it.second == "com.atproto.space.createSpace" }, "nothing made after the refusal")
    }

    @Test
    fun aTakenHandleIsRefusedAsTakenAndMakesNothing() = runTest {
        val repository = repository()
        failingWith["org.atgrp.internal.provisionGroup" to ""] = "HandleNotAvailable"
        val refused = assertFailsWith<ClubHandleTakenException> { repository.create("https://host.test", draft) }
        assertEquals(draft.handle, refused.handle)
        assertTrue(calls.none { it.second == "com.atproto.space.createSpace" }, "nothing made after the refusal")
    }

    @Test
    fun theHostSaysWhetherAHandleIsFree() = runTest {
        val repository = repository()
        assertEquals(false, repository.clubHandleAvailable("taken.clubs.test"))
        assertEquals(true, repository.clubHandleAvailable("lone-peak.clubs.test"))
        failing += "org.atgrp.internal.checkAddress" to ""
        assertNull(repository.clubHandleAvailable("lone-peak.clubs.test"), "a host that can't say doesn't hold Create back")
    }

    @Test
    fun joiningConfirmsOnlyOnceAdmitted() = runTest {
        val repository = repository()
        joinAnswer = """{"status":"pending","request":{"member":"${alice.value}","createdAt":"2026-12-01T10:00:00Z"}}"""
        assertEquals(RequestJoin.Status.PENDING, repository.requestJoin(club).status)
        assertTrue(puts("pds.test").isEmpty())
        // Asked of the club's host, with service auth from the athlete's PDS.
        assertTrue(calls.any { it.first == "host.test" && it.second == "org.atgrp.requestJoin" })
        assertTrue(
            calls.any { it.first == "pds.test" && it.second == "com.atproto.server.getServiceAuth" && "did%3Aweb%3Ahost.test" in it.third },
        )

        joinAnswer = """{"status":"admitted"}"""
        assertEquals(RequestJoin.Status.ADMITTED, repository.requestJoin(club).status)
        assertEquals(listOf(Nsid.ATGRP_CONFIRMATION to "self"), puts("pds.test"))
    }

    @Test
    fun leavingDeletesTheConfirmationToo() = runTest {
        val repository = repository()
        repository.leave(club)
        assertTrue(calls.any { it.first == "host.test" && it.second == "org.atgrp.leaveGroup" })
        assertTrue(
            calls.any { it.first == "pds.test" && it.second == "com.atproto.space.deleteRecord" && Nsid.ATGRP_CONFIRMATION in it.third },
        )
    }

    @Test
    fun aClubAskedToJoinAgainIsNeitherJoinedNorLeftHere() = runTest {
        val repository = repository()
        joinAnswer = """{"status":"admitted"}"""
        repository.requestJoin(club)
        assertEquals(mapOf(club to true), repository.membershipsHere.value)
        repository.leave(club)
        assertEquals(mapOf(club to false), repository.membershipsHere.value)

        joinAnswer = """{"status":"pending","request":{"member":"${alice.value}","createdAt":"2026-12-01T10:00:00Z"}}"""
        repository.requestJoin(club)
        assertEquals(emptyMap(), repository.membershipsHere.value, "its next approval waits for them")
    }

    @Test
    fun deletingTheClubAsksItsHostThenForgetsItHere() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        repository.invite(club, bob, "Come ride")
        repository.delete(club)
        assertTrue(calls.any { it.first == "host.test" && it.second == Nsid.ATGRP_DELETE_GROUP && club.value in it.third })
        assertFalse(repository.canActAs(club), "the session as the club goes with it")
        assertEquals(emptyList(), repository.sentInvites(club))
    }

    @Test
    fun aRefusedDeleteKeepsTheClubAsItWas() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val sent = repository.invite(club, bob, "Come ride")
        failingWith[Nsid.ATGRP_DELETE_GROUP to ""] = "Forbidden"
        assertFails { repository.delete(club) }
        assertTrue(repository.canActAs(club))
        assertEquals(listOf(sent), repository.sentInvites(club))
    }

    @Test
    fun invitesGoIntoTheInviteesInboxAsTheClub() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val uri = repository.invite(club, bob.did, "Come ride")
        assertTrue(uri.startsWith("at:space/did:plc:bob/${Nsid.ATGRP_INBOX}/self/${club.value}/${Nsid.ATGRP_INVITE}/"), uri)
        val put = AtJson.parseToJsonElement(calls.last { it.second == "com.atproto.space.putRecord" }.third).jsonObject
        assertEquals(club.value, put.str("repo"))
        assertEquals("host.test", calls.last { it.second == "com.atproto.space.putRecord" }.first)
    }

    @Test
    fun theInviteesInboxIsNotAskedAboutFirst() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        // Their PDS answers a refused reader SpaceNotFound whether or not the inbox exists, so asking would turn every invite away.
        failingWith["com.atproto.space.authorizeSpaceSync" to ""] = "SpaceNotFound"
        val sent = repository.invite(club, bob, "Come ride")
        assertFalse(calls.any { it.second == "com.atproto.space.getDelegationToken" && Nsid.ATGRP_INBOX in it.third }, "no inbox lookup")
        assertTrue(calls.any { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_INVITE in it.third }, "the invite is written")
        assertEquals(listOf(sent), repository.sentInvites(club))
    }

    @Test
    fun aHostThatRefusesAnInviteForNoInboxSaysSo() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        failingWith["com.atproto.space.putRecord" to Nsid.ATGRP_INVITE] = "SpaceNotFound"
        assertFailsWith<ClubInboxMissingException> { repository.invite(club, bob, "Come ride") }
        assertEquals(emptyList(), repository.sentInvites(club), "nothing remembered for an invite never written")
    }

    @Test
    fun aSentInviteIsRememberedUntilRevoked() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val sent = repository.invite(club, bob, "Come ride")
        assertEquals(listOf(sent), repository.sentInvites(club))
        repository.revokeInvite(club, sent)
        val delete = calls.last { it.second == "com.atproto.space.deleteRecord" }
        assertEquals("host.test", delete.first, "deleted as the club")
        assertTrue(sent.rkey in delete.third && Nsid.ATGRP_INBOX in delete.third, delete.third)
        assertEquals(emptyList(), repository.sentInvites(club))
    }

    @Test
    fun aHandOverMakesTheNewOwnerBeforeTheCallerStepsDown() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.handOver(club, ClubMemberView(bob, roles = listOf(ClubRole.MEMBER)), stayAdmin = true, owners = 1)
        val memberships = puts("host.test").filter { it.first == Nsid.ATGRP_MEMBERSHIP }.map { it.second }
        assertEquals(listOf("did:plc:bob", alice.value), memberships, "Bob is owner before Alice steps down")
        val alices = calls.last { it.second == "com.atproto.space.putRecord" && alice.value in it.third }.third
        assertTrue(""""admin"""" in alices && """"owner"""" !in alices, alices)
        assertFalse(sessions.has(club), "the session as the club goes last")
    }

    @Test
    fun aFailedPromotionLeavesTheCallerOwner() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        failing += "com.atproto.space.putRecord" to Nsid.ATGRP_MEMBERSHIP
        assertFailsWith<XrpcException> {
            repository.handOver(club, ClubMemberView(bob, roles = listOf(ClubRole.MEMBER)), stayAdmin = false, owners = 1)
        }
        assertTrue(calls.none { it.second == "com.atproto.space.deleteRecord" }, "Alice wasn't removed")
        assertTrue(sessions.has(club), "and keeps her session")
    }

    @Test
    fun aFourthOwnerIsRefused() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        assertFailsWith<ClubHandOverRefusedException> {
            repository.handOver(club, ClubMemberView(bob, roles = listOf(ClubRole.MEMBER)), stayAdmin = true, owners = 3)
        }
        assertTrue(puts("host.test").isEmpty(), "nothing written")
    }

    @Test
    fun theLastOwnerCantLeave() = runTest {
        val repository = repository()
        assertFailsWith<ClubHandOverRefusedException> { repository.refuseLastOwnerLeaving(owners = 1, isOwner = true) }
        repository.refuseLastOwnerLeaving(owners = 2, isOwner = true)
        repository.refuseLastOwnerLeaving(owners = 1, isOwner = false)
    }

    @Test
    fun aRequestIsRememberedUntilCancelledAndAGoneOneCountsAsCancelled() = runTest {
        val repository = repository()
        joinAnswer = """{"status":"pending","request":{"member":"${alice.value}","createdAt":"2026-12-01T10:00:00Z"}}"""
        repository.requestJoin(club)
        assertTrue(repository.hasRequested(club))
        failingWith["org.atgrp.cancelJoinRequest" to ""] = "RequestNotFound"
        repository.cancelJoinRequest(club)
        assertFalse(repository.hasRequested(club), "a denied request counts as cancelled")
    }

    @Test
    fun theInboxIsMadeOnTheAthletesOwnPds() = runTest {
        repository().ensureInbox()
        val create = calls.single { it.second == "com.atproto.space.createSpace" }
        assertEquals("pds.test", create.first)
        assertTrue("\"publicWrite\":true" in create.third, create.third)
    }

    @Test
    fun joinRequestsAreReadLiveAndDenied() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        joinRequests = """{"requests":[{"member":"did:plc:bob","createdAt":"2026-12-01T10:00:00Z","message":"hi"}]}"""
        assertEquals(listOf(Did("did:plc:bob")), repository.joinRequests(club).map { it.member })
        repository.denyJoinRequest(club, Did("did:plc:bob"))
        assertTrue(calls.any { it.second == "org.atgrp.denyJoinRequest" && "did:plc:bob" in it.third })
    }

    @Test
    fun theFirstVisitMakesTheInboxAndHasNoInvites() = runTest {
        val clubs = repository()
        assertEquals(emptyList(), clubs.invites())
        val created = calls.single { it.second == "com.atproto.space.createSpace" }.third
        assertTrue(Nsid.ATGRP_INBOX in created && "\"publicWrite\":true" in created, created)
    }

    @Test
    fun anInboxNoClubWroteToHasNoInvites() = runTest {
        inboxWriters = """{"repos":[]}"""
        val clubs = repository()
        assertEquals(emptyList(), clubs.invites())
        assertTrue(calls.none { it.second == "com.atproto.space.createSpace" || it.second == Nsid.CLUB_GET_CLUB_VIEWS })
    }

    @Test
    fun invitesListTheClubsLiveOnesNewestFirst() = runTest {
        inboxWriters = clubWrote
        val invites = repository().invites()
        assertEquals(listOf("live", "open"), invites.map { it.rkey })
        assertEquals("Ride with us", invites.first().message)
        assertEquals("Lone Peak Riders", invites.first().club.displayName)
        assertEquals("at:space/${alice.value}/${Nsid.ATGRP_INBOX}/self/${club.value}/${Nsid.ATGRP_INVITE}/live", invites.first().uri)
    }

    @Test
    fun acceptingJoinsWithTheInviteAndHidesIt() = runTest {
        inboxWriters = clubWrote
        val repository = repository()
        val invite = repository.invites().first()
        repository.acceptInvite(invite)
        val join = calls.single { it.second == "org.atgrp.requestJoin" }.third
        assertTrue(invite.uri in join, join)
        assertTrue(calls.any { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIRMATION in it.third })
        assertEquals(listOf("open"), repository.invites().map { it.rkey })
    }

    @Test
    fun anInviteTakenOnlyAsARequestLeavesTheAthleteRequested() = runTest {
        inboxWriters = clubWrote
        joinAnswer = """{"status":"pending","request":{"member":"${alice.value}","createdAt":"2026-12-01T10:00:00Z"}}"""
        val repository = repository()
        val invite = repository.invites().first()
        assertEquals(RequestJoin.Status.PENDING, repository.acceptInvite(invite))
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIRMATION in it.third }, "no lone confirmation")
        assertTrue(repository.hasRequested(club))
        // Answered: the club's page shows Requested rather than offering the invite again.
        assertTrue(repository.invites().none { it.rkey == invite.rkey })
    }

    @Test
    fun decliningHidesTheInviteOnlyHere() = runTest {
        inboxWriters = clubWrote
        val repository = repository()
        repository.declineInvite(repository.invites().first())
        assertEquals(listOf("open"), repository.invites().map { it.rkey })
        assertTrue(calls.none { it.second == "org.atgrp.requestJoin" || it.second == "com.atproto.space.deleteRecord" })
    }

    @Test
    fun answersMoveInvitesInAnInboxReadBeforeThem() = runTest {
        inboxWriters = clubWrote
        val repository = repository()
        repository
            .inboxOutcome()
            .filterIsInstance<Outcome.Data<ClubInvites>>()
            .map { it.data }
            .test {
                val read = awaitItem()
                assertEquals(listOf("live", "open"), read.pending.map { it.rkey })
                repository.declineInvite(read.pending.first())
                val declined = awaitItem()
                assertEquals(listOf("open"), declined.pending.map { it.rkey })
                assertEquals(listOf("live"), declined.declined.map { it.rkey })
                repository.acceptInvite(declined.declined.first())
                val accepted = awaitItem()
                assertEquals(listOf("open"), accepted.pending.map { it.rkey })
                assertEquals(emptyList(), accepted.declined)
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun readingTheInboxAnnouncesItOnceASession() = runTest {
        inboxWriters = """{"repos":[]}"""
        val clubs = repository()
        clubs.invites()
        clubs.invites()
        val announced = calls.filter { it.second == NotifyInbox.NSID }
        assertEquals(1, announced.size, "once after it succeeds")
        assertTrue("at:space/${alice.value}/${Nsid.ATGRP_INBOX}/self" in announced.single().third, announced.single().third)
    }

    @Test
    fun aNewInboxIsAnnouncedOnceMade() = runTest {
        repository().invites()
        val order = calls.map { it.second }.filter { it == "com.atproto.space.createSpace" || it == NotifyInbox.NSID }
        assertEquals(listOf("com.atproto.space.createSpace", NotifyInbox.NSID), order)
    }

    @Test
    fun aFailedAnnouncementDoesntFailTheReadAndIsTriedAgain() = runTest {
        inboxWriters = """{"repos":[]}"""
        notifyInboxFails = true
        val clubs = repository()
        assertEquals(emptyList(), clubs.invites())
        notifyInboxFails = false
        clubs.invites()
        clubs.invites()
        assertEquals(2, calls.count { it.second == NotifyInbox.NSID }, "the failure, then the one that succeeded")
    }

    @Test
    fun inboxesAmongAsksInBatches() = runTest {
        val athletes = (1..GetInboxes.MAX_ACTORS + 2).map { Did("did:plc:a$it") }
        withInboxes = setOf("did:plc:a1", "did:plc:a27")
        assertEquals(setOf(Did("did:plc:a1"), Did("did:plc:a27")), repository().inboxesAmong(club, athletes))
        assertEquals(2, calls.count { it.second == GetInboxes.NSID })
    }

    @Test
    fun inboxesAmongIsUnknownWhenTheAppViewFails() = runTest {
        withInboxes = null
        assertNull(repository().inboxesAmong(club, listOf(Did("did:plc:a1"))))
    }
}
