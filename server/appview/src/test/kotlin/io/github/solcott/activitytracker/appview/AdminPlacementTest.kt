package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AdminSite
import io.github.solcott.activitytracker.appview.ops.AdminPlacement
import io.github.solcott.activitytracker.appview.ops.AdminPlacement.Placement
import io.github.solcott.activitytracker.appview.ops.WorkerLock
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking

/** A standby AppView hands its admin site to the worker lock's holder (dev/appview-roles). */
class AdminPlacementTest : AdminTestBase() {
    private fun placed(placement: Placement) = AdminSite(config(), db, oauth, listOf(testPage), clock, AdminPlacement { placement })

    @Test
    fun theLockHolderServesTheSite() =
        adminTest({ placed(Placement.Here) }) { client ->
            val page = client.get("/admin/signin") { loopbackHost() }
            assertEquals(HttpStatusCode.OK, page.status)
            assertNull(page.headers["fly-replay"])
        }

    @Test
    fun aStandbyAsksFlyToReplayOnTheHolder() =
        adminTest({ placed(Placement.Replay("m-holder")) }) { client ->
            val page = client.get("/admin/test") { loopbackHost() }
            assertEquals(HttpStatusCode.Conflict, page.status)
            assertEquals("instance=m-holder", page.headers["fly-replay"])
            assertEquals("", page.bodyAsText())
        }

    @Test
    fun aReplayedRequestIsNeverSentOnAgain() =
        adminTest({ placed(Placement.Replay("m-holder")) }) { client ->
            val page =
                client.get("/admin/signin") {
                    loopbackHost()
                    header("fly-replay-src", "instance=m-standby;region=iad;state=")
                }
            assertEquals(HttpStatusCode.ServiceUnavailable, page.status)
            assertNull(page.headers["fly-replay"])
            assertEquals("5", page.headers[HttpHeaders.RetryAfter])
        }

    @Test
    fun withNoHolderTheSiteIsBrieflyUnavailable() =
        adminTest({ placed(Placement.Unavailable) }) { client ->
            val page = client.get("/admin/signin") { loopbackHost() }
            assertEquals(HttpStatusCode.ServiceUnavailable, page.status)
            assertNull(page.headers["fly-replay"])
        }

    @Test
    fun theHolderIsAskedOnlyUntilThisProcessTakesTheLock() = runBlocking {
        val lock = CompletableDeferred<WorkerLock>()
        var asked = 0
        val placement =
            AdminPlacement.lockHolder(lock) {
                asked++
                "m-holder"
            }
        assertEquals(Placement.Replay("m-holder"), placement.place())
        lock.complete(WorkerLock.acquire("jdbc:h2:tcp://127.0.0.1:1/placement", "sa", "") { error("never connects") })
        assertEquals(Placement.Here, placement.place())
        assertEquals(1, asked)
    }

    @Test
    fun withNoHolderNamedPlacementIsUnavailable() = runBlocking {
        val placement = AdminPlacement.lockHolder(CompletableDeferred()) { null }
        assertEquals(Placement.Unavailable, placement.place())
    }

    /** Only a lock connection's tagged name is a machine: the driver's default, from a holder that named none, is never replayed to. */
    @Test
    fun onlyATaggedConnectionNameNamesTheHolder() {
        assertEquals("m-holder", WorkerLock.machineOf("appview-worker:m-holder"))
        assertNull(WorkerLock.machineOf("PostgreSQL JDBC Driver"), "an untagged holder, such as an older version mid-deploy")
        assertNull(WorkerLock.machineOf("appview-worker:"), "tagged with no machine")
        assertNull(WorkerLock.machineOf(""))
        assertNull(WorkerLock.machineOf(null))
    }
}
