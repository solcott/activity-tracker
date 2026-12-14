package io.github.solcott.activitytracker.app.links

import io.github.solcott.activitytracker.app.login.SharedPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** auth/oauth-session: a waiting link names the kind of page it opens, read from its path alone. */
class SharedPageTest {
    private val links = AppLinks(host = null)

    private fun kindOf(path: String): SharedPage? = AppLinkRoutes.sharedPageOf(checkNotNull(links.parse(path)) { path })

    @Test
    fun everyRouteNamesItsKind() {
        val expected =
            linkSamples.values.associate { sample ->
                sample.path to
                    when {
                        sample.path == "/" -> null
                        sample.path.matches(Regex("/profile/[^/]+/activity/.*")) -> SharedPage.Activity
                        sample.path.matches(Regex("/profile/[^/]+/post/.*")) -> SharedPage.Post
                        sample.path.matches(Regex("/profile/[^/]+(/(followers|following|goals|climbing))?")) -> SharedPage.Profile
                        sample.path.startsWith("/club/") -> SharedPage.Club
                        listOf("/segment/", "/trail/", "/site/", "/dive-site/", "/route/").any(sample.path::startsWith) -> SharedPage.Place
                        else -> SharedPage.Page
                    }
            }
        expected.forEach { (path, kind) -> assertEquals(kind, kindOf(path), path) }
    }

    @Test
    fun theNamedKinds() {
        assertEquals(SharedPage.Activity, kindOf("/profile/did:plc:bob/activity/3kact"))
        assertEquals(SharedPage.Activity, kindOf("/profile/did:plc:bob/activity/3kact/map"))
        assertEquals(SharedPage.Profile, kindOf("/profile/bob.test"))
        assertEquals(SharedPage.Profile, kindOf("/profile/did:plc:bob/followers"))
        assertEquals(SharedPage.Profile, kindOf("/profile/did:plc:bob/climbing"))
        assertEquals(SharedPage.Club, kindOf("/club/did:plc:club/event/3kevent1"))
        assertEquals(SharedPage.Place, kindOf("/segment/did:plc:carol/3kseg"))
        assertEquals(SharedPage.Place, kindOf("/trail/did:plc:imp/3kpath"))
        assertEquals(SharedPage.Place, kindOf("/site/did:plc:carol/3ksite"))
        assertEquals(SharedPage.Post, kindOf("/profile/did:plc:bob/post/3kpost"))
        assertEquals(SharedPage.Page, kindOf("/profile/did:plc:bob/gear/3kgear"))
        assertEquals(SharedPage.Page, kindOf("/clubs"))
        assertEquals(SharedPage.Page, kindOf("/settings/account"))
        assertNull(kindOf("/"))
    }
}
