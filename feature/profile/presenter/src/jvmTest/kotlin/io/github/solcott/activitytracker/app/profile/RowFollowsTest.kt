package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import io.github.solcott.activitytracker.app.SessionTestFixture
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.awaitUntil
import io.github.solcott.activitytracker.app.people.RowFollow
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.presenterTestOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive

/** A list's row follow actions (graph/people-lists, Following from a row), over the profile's writes. */
class RowFollowsTest {
    private val fixture = SessionTestFixture()
    private val bob = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test"), viewer = ProfileViewerState())

    @Immutable private data class Rows(val follows: RowFollows, val error: UiError?) : CircuitUiState

    private lateinit var repos: SessionTestFixture.Repos

    private suspend fun follows(block: suspend app.cash.turbine.ReceiveTurbine<Rows>.() -> Unit) {
        repos = fixture.repos()
        val profiles = repos.profiles
        var error: UiError? = null
        presenterTestOf({ Rows(rememberRowFollows(profiles) { error = it }, error) }) {
            block()
            // The outbox sending a write may recompose once more after the state a test waits for; no test asserts on what follows.
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The follows the PDS holds once the queued writes are sent. */
    private suspend fun follows(): Int {
        assertEquals(0, repos.activities.sync(), "the queued writes are sent")
        return fixture.putRecords.count { it["\$type"]?.jsonPrimitive?.content == Nsid.GRAPH_FOLLOW }
    }

    @Test
    fun followTurnsTheRowToFollowing() = runTest {
        fixture.servedProfiles[bob.did.value] = """{"did":"${bob.did.value}","handle":"bob.test"}"""
        follows {
            val first = awaitItem()
            assertEquals(RowFollow.Follow, first.follows.follow(bob))
            first.follows.eventSink(first.follows.toggle(bob))
            val done = awaitUntil { it.follows.follow(bob) == RowFollow.Following && !it.follows.isPending(bob) }
            assertNull(done.error)
            assertEquals(1, follows())
        }
    }

    @Test
    fun anApprovePolicyAccountReadsRequestedAndATapCancels() = runTest {
        fixture.servedProfiles[bob.did.value] = """{"did":"${bob.did.value}","handle":"bob.test","followPolicy":"approve"}"""
        follows {
            val first = awaitItem()
            first.follows.eventSink(first.follows.toggle(bob))
            val requested = awaitUntil { it.follows.follow(bob) == RowFollow.Requested && !it.follows.isPending(bob) }
            // The fake AppView never indexes the follow, so the repository's pending follow answers the second read.
            requested.follows.eventSink(requested.follows.toggle(bob))
            awaitUntil { it.follows.follow(bob) == RowFollow.Follow && !it.follows.isPending(bob) }
        }
    }

    @Test
    fun followingUnfollows() = runTest {
        val follow = AtUri("at://did:plc:alice/${Nsid.GRAPH_FOLLOW}/3kfollow")
        val followed = bob.copy(viewer = ProfileViewerState(following = follow))
        fixture.servedProfiles[bob.did.value] = """{"did":"${bob.did.value}","handle":"bob.test","viewer":{"following":"$follow"}}"""
        follows {
            val first = awaitItem()
            assertEquals(RowFollow.Following, first.follows.follow(followed))
            first.follows.eventSink(first.follows.toggle(followed))
            awaitUntil { it.follows.follow(followed) == RowFollow.Follow && !it.follows.isPending(followed) }
            assertEquals(0, follows())
        }
    }

    @Test
    fun aWriteInFlightShowsProgressAndIgnoresMoreTaps() = runTest {
        fixture.servedProfiles[bob.did.value] = """{"did":"${bob.did.value}","handle":"bob.test"}"""
        follows {
            val first = awaitItem()
            val gate = CompletableDeferred<Unit>()
            fixture.gate = gate
            first.follows.eventSink(first.follows.toggle(bob))
            val pending = awaitUntil { it.follows.isPending(bob) }
            pending.follows.eventSink(pending.follows.toggle(bob))
            first.follows.eventSink(first.follows.toggle(bob))
            fixture.gate = null
            gate.complete(Unit)
            awaitUntil { !it.follows.isPending(bob) && it.follows.follow(bob) == RowFollow.Following }
            assertEquals(1, follows())
        }
    }

    @Test
    fun aTapClearsTheLastFailure() = runTest {
        fixture.servedProfiles[bob.did.value] = """{"did":"${bob.did.value}","handle":"bob.test"}"""
        val profiles = fixture.repos().profiles
        val errors = mutableListOf<UiError?>(UiError(UiError.Kind.UpdateFollow))
        presenterTestOf({ Rows(rememberRowFollows(profiles) { errors += it }, null) }) {
            val first = awaitItem()
            first.follows.eventSink(first.follows.toggle(bob))
            awaitUntil { it.follows.follow(bob) == RowFollow.Following && !it.follows.isPending(bob) }
            assertNull(errors.last())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theViewersOwnRowOffersNoFollow() = runTest {
        follows { assertNull(awaitItem().follows.follow(ProfileViewBasic(did = fixture.did, handle = Handle("alice.test")))) }
    }
}
