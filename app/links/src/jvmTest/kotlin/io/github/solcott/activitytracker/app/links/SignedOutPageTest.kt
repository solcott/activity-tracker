package io.github.solcott.activitytracker.app.links

import io.github.solcott.activitytracker.app.detail.SharedActivityScreen
import io.github.solcott.activitytracker.app.post.SharedPostScreen
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** Which links the web shows signed out (feed/signed-out-pages): an activity's or post's own page, and nothing under or beside it. */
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
    fun subPagesAndOtherPagesWaitForSignIn() = runTest {
        assertNull(pageOf("/profile/alice.test/activity/3kride/data"))
        assertNull(pageOf("/profile/alice.test/activity/3kride/comments"))
        assertNull(pageOf("/profile/alice.test/post/3kpost/quotes"))
        assertNull(pageOf("/profile/alice.test"))
        assertNull(pageOf("/settings"))
        // A handle that doesn't resolve opens nothing signed out.
        assertNull(pageOf("/profile/nobody.test/activity/3kride"))
    }
}
