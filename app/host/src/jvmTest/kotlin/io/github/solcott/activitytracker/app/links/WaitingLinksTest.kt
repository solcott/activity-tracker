package io.github.solcott.activitytracker.app.links

import io.github.solcott.activitytracker.app.login.SharedPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** auth/oauth-session: the login screen names a shared link while it waits, and never one the app opened itself. */
class WaitingLinksTest {
    private val requests = LinkRequests(AppLinks(host = "activitytracker.test"))

    @Test
    fun aSharedActivityIsNamedWhileItWaits() {
        assertNull(requests.shared)
        requests.request("/profile/did:plc:bob/activity/3kact")
        assertEquals(SharedPage.Activity, requests.shared)
        requests.request("https://activitytracker.test/club/did:plc:club")
        assertEquals(SharedPage.Club, requests.shared)
    }

    @Test
    fun openingTheLinkClearsIt() {
        requests.request("/profile/did:plc:bob/activity/3kact")
        requests.handled(checkNotNull(requests.pending.value))
        assertNull(requests.shared)
    }

    @Test
    fun theAppsOwnLinksAreNotNamed() {
        requests.openRecord()
        assertNull(requests.shared)
        requests.openAccount()
        assertNull(requests.shared)
    }
}
