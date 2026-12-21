package io.github.solcott.activitytracker.app.links

import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** ui/share-link, ui/deep-links: the link Share hands on is the page's canonical path on the AppView's public host. */
class ShareLinksTest {
    private val shares = ShareLinks("appview.example.org")
    private val activity = "at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3kx"

    @Test
    fun anActivityAndAPostShareTheirCanonicalHttpsLinks() {
        assertEquals("https://appview.example.org/profile/did:plc:alice/activity/3kx", shares.of(ActivityDetailScreen(activity)))
        assertEquals(
            "https://appview.example.org/profile/did:plc:alice/post/3kp",
            shares.of(PostPageScreen("at://did:plc:alice/${Nsid.FEED_POST}/3kp")),
        )
    }

    @Test
    fun howThePageWasReachedIsLeftOut() {
        assertEquals(shares.of(ActivityDetailScreen(activity)), shares.of(ActivityDetailScreen(activity, suggestOnOpen = true)))
    }

    @Test
    fun aPageOpenedFromAHandleSharesTheDidLink() = runTest {
        val link = checkNotNull(AppLinks(host = null).parse("/profile/alice.bsky.social/activity/3kx"))
        val plan =
            checkNotNull(AppLinkRoutes.plan(link, viewer = "did:plc:bob") { if (it == "alice.bsky.social") "did:plc:alice" else null })
        assertEquals("https://appview.example.org/profile/did:plc:alice/activity/3kx", shares.of(plan.chain.last()))
    }

    @Test
    fun noHttpsHostSharesNothing() {
        assertNull(ShareLinks(null).of(ActivityDetailScreen(activity)))
        assertNull(AppLinkRoutes.shareUrl(ActivityDetailScreen(activity), ""))
    }
}
