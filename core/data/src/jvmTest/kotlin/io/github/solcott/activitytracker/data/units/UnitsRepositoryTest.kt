package io.github.solcott.activitytracker.data.units

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import co.touchlab.kermit.loggerConfigInit
import io.github.solcott.activitytracker.data.TestProfiles
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.send
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import java.nio.channels.UnresolvedAddressException
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@OptIn(ExperimentalKermitApi::class, ExperimentalCoroutinesApi::class)
class UnitsRepositoryTest {
    private val did = Did("did:plc:alice")
    private val logger = Logger(loggerConfigInit(TestLogWriter(Severity.Verbose)))

    /** The profile record in Alice's repo, or null for none. */
    private var profile: String? = null
    private var failWrites = false

    /** While true, reads fail as they would with no network (no DNS). */
    private var offline = false

    /** While true, the PDS refuses reads, which fails the same way every time. */
    private var refused = false
    private var reads = 0
    private val putBodies = mutableListOf<String>()

    /** A mock PDS whose requests run on [dispatcher] when given (a test dispatcher keeps them on the test's scheduler), else Ktor's own. */
    private fun http(dispatcher: CoroutineDispatcher? = null) =
        HttpClient(
            MockEngine(
                MockEngineConfig()
                    .apply { dispatcher?.let { this.dispatcher = it } }
                    .apply {
                        addHandler { request ->
                            val json = headersOf("Content-Type", "application/json")
                            when (request.url.encodedPath) {
                                "/xrpc/com.atproto.repo.getRecord" -> {
                                    reads++
                                    if (offline) throw UnresolvedAddressException()
                                    if (refused)
                                        return@addHandler respond("""{"error":"InvalidRequest"}""", HttpStatusCode.BadRequest, json)
                                    val record = profile
                                    if (record == null) {
                                        respond("""{"error":"RecordNotFound","message":"no record"}""", HttpStatusCode.BadRequest, json)
                                    } else {
                                        respond(
                                            """{"uri":"at://$did/app.activitytracker.actor.profile/self","value":$record}""",
                                            headers = json,
                                        )
                                    }
                                }

                                "/xrpc/com.atproto.repo.putRecord" -> {
                                    if (failWrites) {
                                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                                    } else {
                                        putBodies += (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                                        respond("""{"uri":"at://$did/x/self","cid":"bafyrecx"}""", headers = json)
                                    }
                                }

                                else -> {
                                    respond("", HttpStatusCode.NotFound)
                                }
                            }
                        }
                    },
            ),
        ) {
            expectSuccess = false
        }

    /** The profiles the units are saved through, whose queued saves [ProfileRepository.send] sends. */
    private lateinit var profiles: ProfileRepository

    /**
     * [dispatcher], when given, runs the databases' queries and the mock PDS's requests on it, so a test dispatcher keeps everything on the
     * test's scheduler and no step races the test on another thread.
     */
    private suspend fun repository(default: UnitSystem = UnitSystem.Metric, dispatcher: CoroutineDispatcher? = null): UnitsRepository {
        val queryContext: CoroutineContext? = dispatcher
        val clients = signedInTestSession(http(dispatcher), did = did, logger = logger, queryContext = queryContext).clients
        profiles = TestProfiles(clients, Clock.System, queryContext = queryContext).repository
        return UnitsRepository(profiles, logger, default)
    }

    private fun putRecord(index: Int = putBodies.lastIndex) =
        AtJson.parseToJsonElement(putBodies[index]).jsonObject.getValue("record").jsonObject

    @Test
    fun refreshReadsPreferenceAndKeepsDefaultWithoutOne() = runTest {
        val repo = repository(default = UnitSystem.Metric)
        repo.refresh()
        assertEquals(UnitSystem.Metric, repo.units.value)

        profile = """{"${'$'}type":"app.activitytracker.actor.profile","units":"imperial"}"""
        repo.refresh()
        assertEquals(UnitSystem.Imperial, repo.units.value)

        // Unknown tokens leave the current value alone.
        profile = """{"${'$'}type":"app.activitytracker.actor.profile","units":"cubits"}"""
        repo.refresh()
        assertEquals(UnitSystem.Imperial, repo.units.value)
    }

    @Test
    fun setKeepsOtherProfileFields() = runTest {
        profile = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","sports":["run"]}"""
        val repo = repository()

        repo.set(UnitSystem.Imperial)

        assertEquals(UnitSystem.Imperial, repo.units.value)
        assertEquals(0, profiles.send())
        val record = putRecord()
        assertEquals("imperial", record["units"]?.jsonPrimitive?.content)
        assertEquals("Alice", record["displayName"]?.jsonPrimitive?.content)
        assertEquals("run", record["sports"].toString().trim('[', ']', '"'))
    }

    @Test
    fun setCreatesProfileWhenMissing() = runTest {
        val repo = repository()
        repo.set(UnitSystem.Imperial)
        assertEquals(0, profiles.send())
        val record = putRecord()
        assertEquals("imperial", record["units"]?.jsonPrimitive?.content)
        assertNull(record["displayName"])
        assertEquals(true, "createdAt" in record)
    }

    @Test
    fun aChoiceTheServerCantTakeYetStaysAndIsSentLater() = runTest {
        failWrites = true
        val repo = repository(default = UnitSystem.Metric)
        repo.set(UnitSystem.Imperial)
        assertEquals(UnitSystem.Imperial, repo.units.value)
        assertEquals(1, profiles.send(), "queued until the PDS takes it")

        // Read back before it's sent, the queued choice still shows.
        repo.refresh()
        assertEquals(UnitSystem.Imperial, repo.units.value)

        failWrites = false
        assertEquals(0, profiles.send())
        assertEquals("imperial", putRecord()["units"]?.jsonPrimitive?.content)
    }

    @Test
    fun refreshThatStartsOfflineLoadsPreferenceOnceThePdsAnswers() = runTest {
        profile = """{"${'$'}type":"app.activitytracker.actor.profile","units":"metric"}"""
        offline = true
        val repo = repository(default = UnitSystem.Imperial)

        val refresh = launch { repo.refresh() }
        advanceTimeBy(10.minutes)
        // Still offline: the region default stays, and the read keeps trying.
        assertEquals(UnitSystem.Imperial, repo.units.value)
        assertFalse(refresh.isCompleted)

        offline = false
        refresh.join()
        assertEquals(UnitSystem.Metric, repo.units.value)
    }

    @Test
    fun aRefusedReadStopsTheRefreshInsteadOfTryingAgain() = runTest {
        refused = true
        val repo = repository(default = UnitSystem.Imperial)
        repo.refresh()
        assertEquals(UnitSystem.Imperial, repo.units.value)
        assertEquals(1, reads)
    }

    @Test
    fun refreshStillTryingDoesNotOverwriteALaterSet() = runTest {
        profile = """{"${'$'}type":"app.activitytracker.actor.profile","units":"metric"}"""
        offline = true
        val repo = repository(default = UnitSystem.Metric)

        val refresh = launch { repo.refresh() }
        advanceTimeBy(1.minutes)
        // The athlete picks imperial while the read is still trying; it's queued, not sent.
        repo.set(UnitSystem.Imperial)
        offline = false
        refresh.join()
        assertEquals(UnitSystem.Imperial, repo.units.value)
    }

    @Test
    fun aQueuedChoiceShowsAfterAnOfflineRestart() = runTest {
        profile = """{"${'$'}type":"app.activitytracker.actor.profile","units":"imperial"}"""
        failWrites = true
        // Room and the PDS answer on the test's scheduler, so the queue read and the failed record read are done by runCurrent, and the
        // retry's wait moves only when the test lets virtual time move.
        repository(default = UnitSystem.Imperial, dispatcher = StandardTestDispatcher(testScheduler)).set(UnitSystem.Metric)
        assertEquals(1, profiles.send(), "queued until the PDS takes it")

        // A new session over the same queue (the app restarted) with no network.
        offline = true
        val restarted = UnitsRepository(profiles, logger, UnitSystem.Imperial)
        val refresh = launch { restarted.refresh() }
        // Shown from the queue while the read of the record is still failing.
        runCurrent()
        assertEquals(UnitSystem.Metric, restarted.units.value)
        assertFalse(refresh.isCompleted)

        offline = false
        refresh.join()
        assertEquals(UnitSystem.Metric, restarted.units.value)
    }
}
