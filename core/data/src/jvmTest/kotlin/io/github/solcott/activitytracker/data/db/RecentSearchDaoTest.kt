package io.github.solcott.activitytracker.data.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Recent athlete searches (graph/recent-searches): per account, newest first, one row per account searched, at most 20. */
class RecentSearchDaoTest {
    private val dao = inMemoryDatabase().recentSearches()

    private fun search(did: String, at: Long, account: String = "did:plc:alice") =
        RecentSearchEntity(account, did, "${did.substringAfterLast(':')}.test", searchedAt = at)

    private suspend fun dids(account: String = "did:plc:alice") = dao.observe(account).first().map { it.did }

    @Test
    fun theNewestIsFirst() = runTest {
        dao.record(search("did:plc:bob", 1))
        dao.record(search("did:plc:carol", 2))
        assertEquals(listOf("did:plc:carol", "did:plc:bob"), dids())
    }

    @Test
    fun searchingAgainMovesItToTheTopOnce() = runTest {
        dao.record(search("did:plc:bob", 1))
        dao.record(search("did:plc:carol", 2))
        dao.record(search("did:plc:bob", 3))
        assertEquals(listOf("did:plc:bob", "did:plc:carol"), dids())
    }

    @Test
    fun theOldestGoPastTwenty() = runTest {
        (1..21).forEach { dao.record(search("did:plc:p$it", it.toLong())) }
        val kept = dids()
        assertEquals(RecentSearchDao.MAX, kept.size)
        assertEquals("did:plc:p21", kept.first())
        assertEquals(false, "did:plc:p1" in kept)
    }

    @Test
    fun removeAndClearTouchOnlyTheirAccount() = runTest {
        dao.record(search("did:plc:bob", 1))
        dao.record(search("did:plc:carol", 2))
        dao.record(search("did:plc:dave", 3, account = "did:plc:erin"))
        dao.delete("did:plc:alice", "did:plc:carol")
        assertEquals(listOf("did:plc:bob"), dids())
        dao.clear("did:plc:alice")
        assertEquals(emptyList(), dids())
        assertEquals(listOf("did:plc:dave"), dids("did:plc:erin"))
    }

    @Test
    fun anotherAccountSeesNoneOfThem() = runTest {
        dao.record(search("did:plc:bob", 1))
        assertEquals(emptyList(), dids("did:plc:erin"))
    }
}
