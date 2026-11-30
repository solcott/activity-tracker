package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.OfficialFeatureStatus
import io.github.solcott.activitytracker.appview.db.OfficialStatusDatasets
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.OfficialStatusPoller
import io.github.solcott.activitytracker.traildatasets.DatasetStatus
import io.github.solcott.activitytracker.traildatasets.RefusedDataset
import io.github.solcott.activitytracker.traildatasets.StatusDataset
import io.github.solcott.activitytracker.traildatasets.StatusDatasetsRead
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Polling land managers' live status (segments/official-trail-status). */
class OfficialStatusPollerTest {
    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private var now = Instant.parse("2026-11-28T15:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }

    private val draper =
        StatusDataset(
            id = "us-ut-draper",
            layerUrl = "https://example.org/arcgis/rest/services/Draper_City_Trails_view/FeatureServer/1",
            key = "ID",
            status =
                DatasetStatus(
                    field = "Condition",
                    source = "Draper City",
                    values = mapOf("Open" to "open", "Closed" to "closed", "Not City Maintained" to "unknown"),
                    intervalMinutes = 15,
                ),
        )

    /** What the layer answers: each page's features, or an error. */
    private var pages: List<List<Pair<String, String?>>> = emptyList()
    private var failing = false

    /** A layer that can't page: every request gets its first page, still saying there's more. */
    private var ignoresOffset = false
    private val requests = mutableListOf<HttpRequestData>()

    private val http =
        HttpClient(
            MockEngine { request ->
                requests += request
                if (failing) return@MockEngine respond("""{"error":{"code":500,"message":"down"}}""", HttpStatusCode.OK, json)
                val offset = if (ignoresOffset) 0 else request.url.parameters["resultOffset"]?.toInt() ?: 0
                val index = pages.runningFold(0) { at, page -> at + page.size }.indexOf(offset).coerceAtLeast(0)
                val page = pages.getOrElse(index) { emptyList() }
                val features =
                    page.joinToString(",") { (id, condition) ->
                        """{"attributes":{"ID":"$id","Condition":${condition?.let { "\"$it\"" } ?: "null"}}}"""
                    }
                val more = ignoresOffset || index < pages.lastIndex
                respond("""{"features":[$features],"exceededTransferLimit":$more}""", HttpStatusCode.OK, json)
            },
        )

    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun poller(datasets: List<StatusDataset> = listOf(draper), refused: List<RefusedDataset> = emptyList()) =
        OfficialStatusPoller(db, http, StatusDatasetsRead(datasets, refused), clock)

    private fun states(): Map<String, Pair<String, Long?>> = runBlocking {
        db.tx {
            OfficialFeatureStatus.selectAll().associate {
                it[OfficialFeatureStatus.featureKey] to (it[OfficialFeatureStatus.state] to it[OfficialFeatureStatus.since])
            }
        }
    }

    private fun schedule() = runBlocking {
        db.tx {
            OfficialStatusDatasets.selectAll().single().let {
                Triple(it[OfficialStatusDatasets.nextDueAt], it[OfficialStatusDatasets.lastSuccessAt], it[OfficialStatusDatasets.failures])
            }
        }
    }

    @Test
    fun theFirstPollHasNoStartsAndAsksForKeysAndStatusOnly() = runBlocking {
        pages = listOf(listOf("TC_5" to "Open", "TC_7" to "Closed", "TC_8" to "Not City Maintained", "TC_9" to "Seasonal"))
        val poller = poller()
        poller.configure()
        assertEquals(1, poller.pollDue())
        assertEquals(
            mapOf("TC_5" to ("open" to null), "TC_7" to ("closed" to null), "TC_8" to ("unknown" to null), "TC_9" to ("unknown" to null)),
            states(),
        )
        val url = requests.single().url
        assertTrue(url.encodedPath.endsWith("/FeatureServer/1/query"), url.toString())
        assertEquals("ID,Condition", url.parameters["outFields"])
        assertEquals("false", url.parameters["returnGeometry"])
        assertEquals(
            now.toEpochMilliseconds() to now.toEpochMilliseconds() + 15.minutes.inWholeMilliseconds,
            schedule().let { it.second to it.first },
        )
    }

    @Test
    fun aChangedStateStartsAtThePollThatSawIt() = runBlocking {
        pages = listOf(listOf("TC_7" to "Open"))
        val poller = poller()
        poller.configure()
        poller.pollDue()
        now += 15.minutes
        pages = listOf(listOf("TC_7" to "Closed"))
        poller.pollDue()
        assertEquals("closed" to now.toEpochMilliseconds(), states()["TC_7"])
        now += 15.minutes
        poller.pollDue()
        assertEquals("closed" to (now - 15.minutes).toEpochMilliseconds(), states()["TC_7"], "an unchanged state keeps its start")
    }

    @Test
    fun aPollIsDueOnlyOncePerInterval() = runBlocking {
        pages = listOf(listOf("TC_7" to "Open"))
        val poller = poller()
        poller.configure()
        poller.pollDue()
        now += 14.minutes
        assertEquals(0, poller.pollDue())
        assertEquals(1, requests.size)
    }

    @Test
    fun aFeatureMissingFromACompleteReadBecomesUnknown() = runBlocking {
        pages = listOf(listOf("TC_5" to "Open", "TC_7" to "Closed"))
        val poller = poller()
        poller.configure()
        poller.pollDue()
        now += 15.minutes
        pages = listOf(listOf("TC_5" to "Open"))
        poller.pollDue()
        assertEquals("unknown" to now.toEpochMilliseconds(), states()["TC_7"])
    }

    @Test
    fun aFeatureNoReadListsIsForgottenAfterItsRetention() = runBlocking {
        pages = listOf(listOf("TC_5" to "Open", "TC_7" to "Closed"))
        val poller = poller()
        poller.configure()
        poller.pollDue()
        pages = listOf(listOf("TC_5" to "Open"))
        now += 15.minutes
        poller.pollDue()
        now += OfficialStatusPoller.UNLISTED_RETENTION - 15.minutes
        poller.pollDue()
        assertEquals(setOf("TC_5", "TC_7"), states().keys, "kept as unknown through its retention")
        now += 15.minutes
        poller.pollDue()
        assertEquals(setOf("TC_5"), states().keys)
        assertEquals("open" to null, states()["TC_5"], "a listed feature is kept, its start untouched")
    }

    @Test
    fun aLayerServingItsFirstPageAgainFailsAtOnce() = runBlocking {
        pages = listOf(listOf("TC_1" to "Open", "TC_2" to "Closed"))
        ignoresOffset = true
        val poller = poller()
        poller.configure()
        assertEquals(0, poller.pollDue())
        assertEquals(2, requests.size, "stopped at the repeated page, not after 50")
        assertEquals(emptyMap(), states())
    }

    @Test
    fun pagesAreReadUntilTheLayerSaysNoMore() = runBlocking {
        pages = listOf(listOf("TC_1" to "Open", "TC_2" to "Open"), listOf("TC_3" to "Closed"))
        val poller = poller()
        poller.configure()
        poller.pollDue()
        assertEquals(setOf("TC_1", "TC_2", "TC_3"), states().keys)
        assertEquals(listOf("0", "2"), requests.map { it.url.parameters["resultOffset"] })
    }

    @Test
    fun errorsKeepStatesAndBackOffDoublingUpToFourIntervals() = runBlocking {
        pages = listOf(listOf("TC_7" to "Closed"))
        val poller = poller()
        poller.configure()
        poller.pollDue()
        val read = now
        failing = true
        now += 15.minutes
        assertEquals(0, poller.pollDue())
        assertEquals((now + 30.minutes).toEpochMilliseconds(), schedule().first, "retried after 30 minutes")
        now += 30.minutes
        poller.pollDue()
        assertEquals((now + 60.minutes).toEpochMilliseconds(), schedule().first, "then after 60")
        now += 60.minutes
        poller.pollDue()
        assertEquals((now + 60.minutes).toEpochMilliseconds(), schedule().first, "never more than 4 intervals")
        assertEquals("closed" to null, states()["TC_7"], "the last read's states kept")
        assertEquals(read.toEpochMilliseconds(), schedule().second, "no success since")
        failing = false
        now += 60.minutes
        assertEquals(1, poller.pollDue())
        assertEquals(0, schedule().third)
    }

    @Test
    fun anUnconfiguredDatasetIsForgotten() = runBlocking {
        pages = listOf(listOf("TC_7" to "Closed"))
        poller().apply {
            configure()
            pollDue()
        }
        poller(datasets = emptyList(), refused = listOf(RefusedDataset("us-ut-draper.json", "interval"))).configure()
        assertTrue(states().isEmpty())
        assertTrue(runBlocking { db.tx { OfficialStatusDatasets.selectAll().empty() } })
        assertFalse(requests.isEmpty())
    }

    @Test
    fun aBlankKeyIsSkipped() = runBlocking {
        pages = listOf(listOf(" " to "Closed", "TC_5" to null))
        val poller = poller()
        poller.configure()
        poller.pollDue()
        assertEquals(mapOf("TC_5" to ("unknown" to null)), states())
        assertNull(states()[" "])
    }
}
