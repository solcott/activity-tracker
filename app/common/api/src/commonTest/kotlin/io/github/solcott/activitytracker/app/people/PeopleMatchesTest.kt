package io.github.solcott.activitytracker.app.people

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PeopleMatchesTest {
    private val erin = ProfileViewBasic(Did("did:plc:erin"), Handle("erin.test"), displayName = "Erin Park")
    private val carol = ProfileViewBasic(Did("did:plc:carol"), Handle("cvance.test"), displayName = "Carol Vance")
    private val zoe = ProfileViewBasic(Did("did:plc:zoe"), Handle("zoe.test"), displayName = "Zoë Ångström")
    private val bare = ProfileViewBasic(Did("did:plc:bare"), Handle("trailrunner.bsky.social"))

    @Test
    fun aWordStartMatches() {
        assertTrue(PeopleSearch.matches(erin, "er"))
        assertTrue(PeopleSearch.matches(carol, "car"))
        assertTrue(PeopleSearch.matches(carol, "CAR van"))
    }

    @Test
    fun theMiddleOfAWordDoesNot() {
        assertFalse(PeopleSearch.matches(carol, "rol"))
        assertFalse(PeopleSearch.matches(erin, "car"))
    }

    @Test
    fun accentsAreIgnored() {
        assertTrue(PeopleSearch.matches(zoe, "zoe ang"))
        assertTrue(PeopleSearch.matches(zoe, "Zoë"))
    }

    @Test
    fun aHandleMatches() {
        assertTrue(PeopleSearch.matches(bare, "trail"))
        assertTrue(PeopleSearch.matches(bare, "@trailrunner"))
        assertTrue(PeopleSearch.matches(carol, "cvance"))
    }

    @Test fun aBlankQueryFindsEveryone() = assertTrue(PeopleSearch.matches(bare, "  "))
}
