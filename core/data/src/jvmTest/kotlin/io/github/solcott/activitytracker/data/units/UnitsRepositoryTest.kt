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
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@OptIn(ExperimentalKermitApi::class)
class UnitsRepositoryTest {
    private val did = Did("did:plc:alice")
    private val logger = Logger(loggerConfigInit(TestLogWriter(Severity.Verbose)))

    /** The profile record in Alice's repo, or null for none. */
    private var profile: String? = null
    private var failWrites = false
    private val putBodies = mutableListOf<String>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.repo.getRecord" -> {
                        val record = profile
                        if (record == null) {
                            respond("""{"error":"RecordNotFound","message":"no record"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            respond("""{"uri":"at://$did/app.activitytracker.actor.profile/self","value":$record}""", headers = json)
                        }
                    }

                    "/xrpc/com.atproto.repo.putRecord" -> {
                        if (failWrites) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            putBodies += (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                            respond("""{"uri":"at://$did/x/self","cid":"bafyrec"}""", headers = json)
                        }
                    }

                    else -> {
                        respond("", HttpStatusCode.NotFound)
                    }
                }
            },
        ) {
            expectSuccess = false
        }

    /** The profiles the units are saved through, whose queued saves [ProfileRepository.send] sends. */
    private lateinit var profiles: ProfileRepository

    private suspend fun repository(default: UnitSystem = UnitSystem.Metric): UnitsRepository {
        val clients = signedInTestSession(http, did = did, logger = logger).clients
        profiles = TestProfiles(clients, Clock.System).repository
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
}
