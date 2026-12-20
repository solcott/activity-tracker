package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** The athlete's clubs and their unread discussion counts for a sidebar (ui/ios-native-shell's Your clubs). */
class SidebarClubsTest : ClubRepositoryFixture() {
    private val divers = Did("did:plc:divers")
    private val runners = Did("did:plc:runners")
    private val at = Instant.parse("2026-12-01T10:00:00Z")

    private fun basic(did: Did, name: String) =
        """{"did":"${did.value}","handle":"${name.lowercase().replace(' ', '-')}.test","displayName":"$name",""" +
            """"avatar":"https://cdn.test/${did.value}.jpg","sports":[],"kind":"club","joinPolicy":"open","visibility":"public",""" +
            """"memberCount":3,"access":"full"}"""

    private fun thread(club: Did, rkey: String, lastActivity: Instant) =
        ClubThreadView(
            uri = AtUri.of(bob.did, Nsid.CLUB_THREAD, rkey),
            cid = Cid("bafyrei$rkey"),
            club = club,
            author = ProfileViewBasic(did = bob.did, handle = Handle("bob.test")),
            title = "Thread $rkey",
            createdAt = at,
            indexedAt = at,
            lastActivity = lastActivity,
        )

    private fun threadsOf(club: Did, vararg threads: ClubThreadView) {
        clubAnswers[Nsid.CLUB_GET_THREADS to club.value] =
            AtJson.encodeToString(GetThreads.Output.serializer(), GetThreads.Output(threads.toList()))
    }

    private fun serveClubs() {
        appViewAnswers[Nsid.CLUB_GET_CLUBS] =
            """{"clubs":[${basic(divers, "Salt Lake Divers")},${basic(runners, "Wasatch Trail Runners")}]}"""
    }

    @Suppress("InjectDispatcher") // Real time: runTest's virtual clock would skip the timeout while the fakes answer on other threads.
    private suspend fun SidebarClubs.awaitCounts(expected: Map<String, Int?>) =
        withContext(Dispatchers.Default) {
            withTimeout(10.seconds) { clubs.first { list -> list.associate { it.did to it.unread } == expected } }
        }

    private fun requests(method: String) = calls.count { it.first == "appview.test" && it.second == method }

    @Test
    fun eachClubShowsHowManyThreadsMovedSinceItsDiscussionsWereOpenedAndOpeningClearsIt() = runTest {
        val repository = repository()
        val discussions = discussions()
        serveClubs()
        threadsOf(divers, thread(divers, "3ka", at), thread(divers, "3kb", at + 1.hours))
        threadsOf(runners)
        val sidebar = SidebarClubs(repository, discussions)

        backgroundScope.launch { sidebar.run() }
        val listed = sidebar.awaitCounts(mapOf(divers.value to 2, runners.value to 0))
        assertEquals(listOf("Salt Lake Divers", "Wasatch Trail Runners"), listed.map { it.name })
        assertEquals("https://cdn.test/${divers.value}.jpg", listed.first().avatar)

        discussions.markOpened(divers)
        sidebar.awaitCounts(mapOf(divers.value to 0, runners.value to 0))
        assertEquals(2, requests(Nsid.CLUB_GET_THREADS), "a count after opening reads no threads again")
    }

    @Test
    fun aClubWhoseThreadsCantBeReadShowsNoBadge() = runTest {
        val repository = repository()
        serveClubs()
        threadsOf(runners, thread(runners, "3ka", at))
        clubAnswers[Nsid.CLUB_GET_THREADS to divers.value] = null
        val sidebar = SidebarClubs(repository, discussions())

        backgroundScope.launch { sidebar.run() }
        sidebar.awaitCounts(mapOf(divers.value to null, runners.value to 1))
    }

    @Test
    fun nothingIsReadUntilAsked() = runTest {
        val repository = repository()
        serveClubs()
        val sidebar = SidebarClubs(repository, discussions())
        assertEquals(emptyList(), sidebar.clubs.value)
        assertTrue(calls.none { it.second == Nsid.CLUB_GET_CLUBS || it.second == Nsid.CLUB_GET_THREADS })
    }
}
