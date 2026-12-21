package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What a signed-out profile page is served (profile/signed-out-profile): the profile's view, counts and lists from `getProfile` and
 * `getAuthorActivities` with no viewer hold Public activities alone, count only the followers listed signed out, and answer every profile
 * that can't show signed out exactly as an unknown one.
 */
class SignedOutProfileTest : ModerationTestBase() {
    private fun optOut(did: String) =
        commit(did, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${did.last()}","hideWhenSignedOut":true}""")

    /** [did]'s Bluesky profile with the self-labels [labels]. */
    private fun bskyProfile(did: String, labels: List<String>) =
        commit(
            did,
            Nsid.BSKY_ACTOR_PROFILE,
            "self",
            """{"${'$'}type":"${Nsid.BSKY_ACTOR_PROFILE}","displayName":"x",""" +
                """"labels":{"${'$'}type":"com.atproto.label.defs#selfLabels",""" +
                """"values":[${labels.joinToString(",") { """{"val":"$it"}""" }}]}}""",
        )

    /** Alice has a Public, a Followers, a Mutuals and an Only me run; bob and carol follow her. */
    private fun aliceWithEverything() {
        listOf(alice, bob, carol).forEach(::profile)
        post(alice, "3kpub")
        post(alice, "3kfol", Visibility.FOLLOWERS)
        post(alice, "3kmut", Visibility.MUTUALS)
        post(alice, "3kself", Visibility.SELF)
        follow(bob, alice)
        follow(carol, alice)
        follow(alice, bob)
    }

    @Test
    fun aProfileSignedOutHoldsPublicActivitiesAndListedFollowersOnly() = testApplication {
        start()
        aliceWithEverything()
        optOut(carol)

        val view = client.query(GetProfile.method, null, "?actor=$alice")
        assertEquals(1, view.activitiesCount, "the Public run alone")
        assertEquals(1, view.followersCount, "carol opted out, so she isn't listed or counted")
        assertEquals(1, view.followsCount)
        assertEquals(null, view.viewer)
        val followers = client.query(GetFollowers.method, null, "?actor=$alice").followers.map { it.did.value }
        assertEquals(listOf(bob), followers, "the count matches the list")
        val runs = client.query(GetAuthorActivities.method, null, "?actor=$alice&limit=50").activities.map { it.uri.rkey }
        assertEquals(listOf("3kpub"), runs)

        // A follower who is signed in sees more: the signed-out page is never wider than a stranger's.
        assertEquals(3, client.query(GetProfile.method, bob, "?actor=$alice").activitiesCount, "Public, Followers and Mutuals")
    }

    @Test
    fun everyProfileThatCantShowSignedOutAnswersAsUnknown() = testApplication {
        start()
        aliceWithEverything()
        val unknown = client.raw(GetProfile.method.nsid, null, "?actor=did:plc:nobody").bodyAsText()
        assertTrue("ProfileNotFound" in unknown, unknown)

        suspend fun hidden(why: String) {
            assertEquals(notFound, client.profileStatus(alice, null), why)
            assertTrue("ProfileNotFound" in client.raw(GetProfile.method.nsid, null, "?actor=$alice").bodyAsText(), why)
            assertEquals(notFound, client.raw(GetAuthorActivities.method.nsid, null, "?actor=$alice").status, why)
        }

        optOut(alice)
        hidden("opted out")
        profile(alice)
        bskyProfile(alice, listOf("!no-unauthenticated"))
        hidden("labelled !no-unauthenticated")
        bskyProfile(alice, emptyList())
        assertEquals(alice, client.query(GetProfile.method, null, "?actor=$alice").did.value, "label removed")
        label(alice, "!takedown")
        hidden("taken down")
        label(alice, "!takedown", neg = true)
        account(alice, active = false, status = "deactivated")
        hidden("not served")
        account(alice, active = true)
        assertEquals(alice, client.query(GetProfile.method, null, "?actor=$alice").did.value, "shown again")
    }
}
