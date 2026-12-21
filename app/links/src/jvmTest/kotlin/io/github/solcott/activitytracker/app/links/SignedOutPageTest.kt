package io.github.solcott.activitytracker.app.links

import io.github.solcott.activitytracker.app.detail.SharedActivityScreen
import io.github.solcott.activitytracker.app.post.SharedPostScreen
import io.github.solcott.activitytracker.app.profile.SharedProfileScreen
import io.github.solcott.activitytracker.app.segment.SharedPathScreen
import io.github.solcott.activitytracker.app.segment.SharedSegmentScreen
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/**
 * Which links the web shows signed out (feed/signed-out-pages, profile/signed-out-profile, segments/signed-out-segment-pages): an
 * activity's, post's, profile's, segment's or trail's own page, and nothing under or beside it.
 */
class SignedOutPageTest {
    private val links = AppLinks(host = null)

    private suspend fun pageOf(path: String) =
        AppLinkRoutes.signedOutPageOf(checkNotNull(links.parse(path)) { path }) { handle ->
            "did:plc:alice".takeIf { handle == "alice.test" }
        }

    @Test
    fun anActivitysOwnPageShowsSignedOut() = runTest {
        val uri = "at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3kride"
        assertEquals(SharedActivityScreen(uri), pageOf("/profile/alice.test/activity/3kride"))
        assertEquals(SharedActivityScreen(uri), pageOf("/profile/did:plc:alice/activity/3kride"))
    }

    @Test
    fun aPostsOwnPageShowsSignedOut() = runTest {
        assertEquals(SharedPostScreen("at://did:plc:alice/${Nsid.FEED_POST}/3kpost"), pageOf("/profile/alice.test/post/3kpost"))
    }

    @Test
    fun aProfilesOwnPageShowsSignedOutByHandleOrDid() = runTest {
        assertEquals(SharedProfileScreen("did:plc:alice"), pageOf("/profile/alice.test"))
        assertEquals(SharedProfileScreen("did:plc:alice"), pageOf("/profile/did:plc:alice"))
    }

    @Test
    fun aSegmentsAndATrailsOwnPagesShowSignedOut() = runTest {
        assertEquals(SharedSegmentScreen("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3kseg"), pageOf("/segment/alice.test/3kseg"))
        assertEquals(SharedPathScreen("at://did:plc:alice/${Nsid.FEED_PATH}/anns"), pageOf("/trail/did:plc:alice/anns"))
    }

    @Test
    fun subPagesAndOtherPagesWaitForSignIn() = runTest {
        assertNull(pageOf("/profile/alice.test/activity/3kride/data"))
        assertNull(pageOf("/profile/alice.test/activity/3kride/comments"))
        assertNull(pageOf("/profile/alice.test/post/3kpost/quotes"))
        assertNull(pageOf("/profile/alice.test/followers"))
        assertNull(pageOf("/profile/alice.test/following"))
        assertNull(pageOf("/segment/alice.test/3kseg/leaderboard"))
        assertNull(pageOf("/site/alice.test/3ksite"))
        assertNull(pageOf("/club/alice.test"))
        assertNull(pageOf("/settings"))
        // A handle that doesn't resolve opens nothing signed out.
        assertNull(pageOf("/profile/nobody.test/activity/3kride"))
    }
}
