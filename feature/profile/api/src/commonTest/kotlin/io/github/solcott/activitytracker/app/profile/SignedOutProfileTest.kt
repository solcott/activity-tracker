package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationProfile
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.uistate.ContentState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a profile shared with someone who isn't signed in drops (profile/signed-out-profile). */
class SignedOutProfileTest {
    private val bob = ProfileView(did = Did("did:plc:bob"), handle = Handle("bob.test"), displayName = "Bob")

    private fun state(profile: ProfileView = bob, signedOut: SignedOutViewer? = SignedOutViewer("Bob")) =
        ProfileState(content = ContentState(profile), signedOut = signedOut)

    @Test
    fun signedOutDropsTheMoreMenu() {
        assertFalse(state().offersMoreMenu)
        assertTrue(state(signedOut = null).offersMoreMenu)
    }

    @Test
    fun anAthleteKeepsActivitiesAndPosts() {
        assertEquals(listOf(ProfileTab.Activities, ProfileTab.Posts), state().tabs.map { it.tab })
    }

    @Test
    fun anOrganizationKeepsOnlyPosts() {
        val league = bob.copy(organization = OrganizationProfile(kind = "league"))
        assertEquals(listOf(ProfileTab.Posts), state(league).tabs.map { it.tab })
        assertEquals(ProfileTab.Posts, state(league).shownTab)
        assertEquals(listOf(ProfileTab.Updates, ProfileTab.Posts), state(league, signedOut = null).tabs.map { it.tab })
    }

    @Test
    fun followIsThePrimaryActionWithNoOwnToolsOrWeek() {
        val shown = state()
        assertEquals(ProfileActions.Follow, shown.actions)
        assertFalse(shown.followPrimary, "the card's Sign in is the page's one filled button")
        assertFalse(shown.showsInbox)
        assertFalse(shown.showsClimbing)
        assertEquals(null, shown.week)
    }
}
