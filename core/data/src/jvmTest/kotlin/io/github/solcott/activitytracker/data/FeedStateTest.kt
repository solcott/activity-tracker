package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.feedstate.LocalPosts
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertSame
import kotlinx.coroutines.test.runTest

/** The feed lays over its reads the very overlays lower domains write to: [FeedRepository] forwards to its state, never copies it. */
class FeedStateTest {
    @Test
    fun feedForwardsItsStatesOverlays() = runTest {
        val (db, _, clients) = signedInTestSession(HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) }))
        val likes = LocalLikes()
        val posts = LocalPosts()
        val feed = FeedRepository(db, clients, likes, Logger, posts)
        val state = feed.state

        assertSame(likes, state.localLikes)
        assertSame(posts, feed.localPosts)
        assertSame(state.localPosts, feed.localPosts)
        assertSame(state.heldPhotos, feed.heldPhotos)
        assertSame(state.rewrites, feed.rewrites)
        assertSame(state.localStreams, feed.localStreams)
        assertSame(state.deletes, feed.deletes)
        assertSame(state.localComments, feed.localComments)
        assertSame(state.commentMoves, feed.commentMoves)
        assertSame(state.localBlocks, feed.localBlocks)
        assertSame(state.localReposts, feed.localReposts)
        assertSame(state.localQuotes, feed.localQuotes)
    }
}
