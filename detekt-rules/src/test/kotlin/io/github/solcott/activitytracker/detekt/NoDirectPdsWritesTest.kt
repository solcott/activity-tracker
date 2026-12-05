package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.TestConfig
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoDirectPdsWritesTest {
    private val rule =
        NoDirectPdsWrites(
            TestConfig(
                "executors" to listOf("OutboxProcessor", "Places"),
                "allowed" to listOf("PrivacyZones", "RouteTrimmer.sweepLocked"),
            ),
        )

    private fun findings(code: String, file: String = "Repo.kt") = rule.lint(compileContentForTest(code.trimIndent(), file))

    @Test
    fun flagsEveryWriteOutsideTheOutbox() {
        val code =
            """
            package io.github.solcott.activitytracker.data.profile

            class Repo(private val clients: SessionClients) {
                suspend fun save() {
                    clients.pds.putRecord(repo, "c", "self", record)
                    clients.spaces.deleteRecord(space, "c", "self")
                    clients.pds.applyWrites(writes)
                    clients.pds.uploadBlob(bytes, "image/webp")
                    clients.writeOwn("c", "self", record, null)
                    clients.writeSelfRecord("c", "self", serializer, record)
                    sessions.call(club) { it.createRecord(repo, "c", record) }
                }
            }
            """
        val found = findings(code)
        assertEquals(7, found.size)
        assertTrue(found.first().message.contains("Repo.save"))
    }

    @Test
    fun allowsTheExecutorsAndTheConfiguredExceptions() {
        val executor =
            """
            package io.github.solcott.activitytracker.data.activity

            class OutboxProcessor(private val clients: SessionClients) {
                private suspend fun send(row: OutboxEntity) { clients.pds.putRecord(repo, row.collection, row.rkey, record) }
            }
            """
        val helper =
            """
            package io.github.solcott.activitytracker.data.activity

            internal suspend fun SessionClients.writeOwn(collection: String, rkey: String, record: JsonObject, place: SpaceUri?) {
                spaces.putRecord(place, collection, rkey, record)
            }
            """
        val immediate =
            """
            package io.github.solcott.activitytracker.data.activity

            class PrivacyZones(private val clients: SessionClients) {
                suspend fun save(record: Record) { clients.writeSelfRecord("c", "self", serializer, record) }
            }
            """
        assertEquals(emptyList(), findings(executor, "OutboxProcessor.kt"))
        assertEquals(emptyList(), findings(helper, "Places.kt"))
        assertEquals(emptyList(), findings(immediate, "PrivacyZones.kt"))
    }

    @Test
    fun anAllowedFunctionDoesntAllowTheRestOfItsClass() {
        val code =
            """
            package io.github.solcott.activitytracker.data.activity

            class RouteTrimmer(private val clients: SessionClients) {
                private suspend fun sweepLocked() { run { clients.spaces.putRecord(space, "marker", "self", record) } }
                suspend fun other() { clients.spaces.putRecord(space, "c", "self", record) }
            }
            """
        assertEquals(1, findings(code, "RouteTrimmer.kt").size)
    }

    @Test
    fun ignoresOwnHelpersOtherPackagesAndTests() {
        val ownHelper =
            """
            package io.github.solcott.activitytracker.data.activity

            class Trimmer {
                private suspend fun putRecord(rkey: String): Boolean = true
                suspend fun go() = putRecord("3k")
            }
            """
        val xrpc =
            """
            package io.github.solcott.activitytracker.atproto.space

            class SpaceClient(private val xrpc: XrpcClient) {
                suspend fun putRecord(space: SpaceUri) = xrpc.putRecord(space)
            }
            """
        val test =
            """
            package io.github.solcott.activitytracker.data

            class RepoTest { fun put() { pds.putRecord(repo, "c", "self", record) } }
            """
        assertEquals(emptyList(), findings(ownHelper))
        assertEquals(emptyList(), findings(xrpc, "SpaceClient.kt"))
        assertEquals(emptyList(), findings(test, "RepoTest.kt"))
    }

    @Test
    fun withoutConfigEveryWriteIsFlagged() {
        val code =
            """
            package io.github.solcott.activitytracker.data.activity

            class OutboxProcessor(private val clients: SessionClients) {
                suspend fun send() { clients.pds.putRecord(repo, "c", "r", record) }
            }
            """
        assertEquals(1, NoDirectPdsWrites(Config.empty).lint(compileContentForTest(code.trimIndent(), "OutboxProcessor.kt")).size)
    }
}
