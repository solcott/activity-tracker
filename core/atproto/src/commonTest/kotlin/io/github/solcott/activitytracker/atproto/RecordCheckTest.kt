package io.github.solcott.activitytracker.atproto

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import co.touchlab.kermit.loggerConfigInit
import io.github.solcott.activitytracker.atproto.xrpc.InvalidRecordException
import io.github.solcott.activitytracker.atproto.xrpc.RecordCheck
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.atproto.ApplyWrites
import io.github.solcott.activitytracker.lexicon.atproto.CreateRecord
import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.validation.RecordViolation
import io.github.solcott.activitytracker.lexicon.validation.Rule
import io.ktor.http.content.OutgoingContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** The record check an [XrpcClient] runs on repo and space writes (data/record-validation). */
@OptIn(ExperimentalKermitApi::class)
class RecordCheckTest {
    private val network = MockNetwork()
    private val logs = TestLogWriter(Severity.Verbose)

    /** `com.example.note`'s `text` is at most 10 characters; `com.example.*` is ours, unknown to a PDS, and `org.other.*` resolvable. */
    private val check =
        object : RecordCheck {
            override val rules = "test"

            override fun check(collection: String, record: JsonElement): RecordViolation? {
                val text = (record.jsonObject["text"] as? JsonPrimitive)?.content.orEmpty()
                return if (text.length > MAX) RecordViolation(collection, "text", Rule.MaxLength(MAX)) else null
            }

            override fun pdsValidates(collection: String) = !collection.startsWith("com.example.")
        }
    private val client = XrpcClient(network.client, { "http://pds.test" }, recordCheck = check, logger = Logger(loggerConfigInit(logs)))
    private val repo = Did("did:plc:alice")

    private fun note(text: String) = buildJsonObject {
        put("\$type", "com.example.note")
        put("text", text)
    }

    private fun sentBody(): JsonObject =
        AtJson.decodeFromString(
            JsonObject.serializer(),
            (network.requests.single().body as OutgoingContent.ByteArrayContent).bytes().decodeToString(),
        )

    private fun route(nsid: String, output: String = """{"uri":"at://did:plc:alice/c/r","cid":"bafyreid"}""") =
        network.on("pds.test/xrpc/$nsid") { respondJson(output) }

    @Test
    fun anInvalidRecordSendsNothing() = runTest {
        route(PutRecord.method.nsid)
        val e =
            assertFailsWith<InvalidRecordException> {
                client.procedure(PutRecord.method, PutRecord.Input(repo, "com.example.note", "r", note("far too long a note")))
            }
        assertEquals(InvalidRecordException.LOCAL_INVALID_RECORD, e.error)
        assertEquals(400, e.status)
        assertEquals(RecordViolation("com.example.note", "text", Rule.MaxLength(MAX)), e.violation)
        assertTrue(network.requests.isEmpty())
    }

    @Test
    fun aValidRecordIsSentUnchangedWithValidateFalseForOurs() = runTest {
        route(PutRecord.method.nsid)
        client.procedure(PutRecord.method, PutRecord.Input(repo, "com.example.note", "r", note("short")))
        val body = sentBody()
        assertEquals(note("short"), body["record"])
        assertEquals(JsonPrimitive(false), body["validate"])
    }

    @Test
    fun aResolvableCollectionLeavesValidateOut() = runTest {
        route(CreateRecord.method.nsid)
        client.procedure(CreateRecord.method, CreateRecord.Input(repo, "org.other.mirror", note("short")))
        assertFalse("validate" in sentBody())
    }

    @Test
    fun aBatchOfResolvableWritesLeavesValidateOut() = runTest {
        route(ApplyWrites.method.nsid, "{}")
        val writes = listOf(ApplyWrites.create("org.other.mirror", "a", note("one")), ApplyWrites.delete("com.example.note", "b"))
        client.procedure(ApplyWrites.method, ApplyWrites.Input(repo, writes))
        assertFalse("validate" in sentBody())
    }

    @Test
    fun aMixedBatchSendsValidateFalse() = runTest {
        route(ApplyWrites.method.nsid, "{}")
        val writes =
            listOf(ApplyWrites.create("org.other.mirror", "a", note("one")), ApplyWrites.update("com.example.note", "b", note("two")))
        client.procedure(ApplyWrites.method, ApplyWrites.Input(repo, writes))
        assertEquals(JsonPrimitive(false), sentBody()["validate"])
    }

    @Test
    fun anInvalidWriteInABatchSendsNoneOfIt() = runTest {
        route(ApplyWrites.method.nsid, "{}")
        val writes =
            listOf(
                ApplyWrites.create("org.other.mirror", "a", note("one")),
                ApplyWrites.update("com.example.note", "b", note("x".repeat(11))),
            )
        assertFailsWith<InvalidRecordException> { client.procedure(ApplyWrites.method, ApplyWrites.Input(repo, writes)) }
        assertTrue(network.requests.isEmpty())
    }

    @Test
    fun aSpaceWriteIsCheckedAndSendsValidateFalse() = runTest {
        route(Space.PutRecord.method.nsid, """{"uri":"at:space/x","cid":"bafyreid"}""")
        val space = SpaceUri("at:space/did:plc:alice/com.example.space/self")
        assertFailsWith<InvalidRecordException> {
            client.procedure(Space.PutRecord.method, Space.PutRecord.Input(space, repo, "org.other.mirror", "r", note("x".repeat(11))))
        }
        client.procedure(Space.PutRecord.method, Space.PutRecord.Input(space, repo, "org.other.mirror", "r", note("short")))
        assertEquals(JsonPrimitive(false), sentBody()["validate"])
    }

    @Test
    fun aRefusalLogsWhereAndWhyButNeverTheValue() = runTest {
        val secret = "my private note"
        assertFailsWith<InvalidRecordException> {
            client.procedure(PutRecord.method, PutRecord.Input(repo, "com.example.note", "r", note(secret)))
        }
        logs.assertCount(1)
        logs.assertLast { severity == Severity.Warn && tag == "XrpcClient" && "com.example.note text" in message && secret !in message }
    }

    @Test
    fun aClientWithoutACheckSendsWhatItIsGiven() = runTest {
        route(PutRecord.method.nsid)
        XrpcClient(network.client, "http://pds.test")
            .procedure(PutRecord.method, PutRecord.Input(repo, "com.example.note", "r", note("far too long a note")))
        assertFalse("validate" in sentBody())
    }

    private companion object {
        const val MAX = 10
    }
}
