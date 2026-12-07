package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * The feed card's previews on an activity record (feed/feed-cards): untrusted, so served cut to the lexicon's length and never negative.
 */
class FeedCardPreviewsTest {
    private val bob = "did:plc:bob"
    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer = Indexer(db, handles = { did -> did.value.substringAfterLast(':') + ".test" })
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier("did:web:localhost%3A8081", keys = { null })

    private fun commit(rkey: String, record: String) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = bob,
                time = "2026-09-30T12:00:00.000000Z",
                operation = "create",
                collection = Nsid.FEED_ACTIVITY,
                rkey = rkey,
                record = AtJson.parseToJsonElement(record).jsonObject,
                cid = "bafy$rkey",
            ),
        )
    }

    @Test
    fun servesPreviewsCutToTheLexiconsLength() = testApplication {
        application { appView(config, db, verifier) }
        val speeds = (1..70).joinToString(",")
        commit(
            "3kski",
            """{"sport":"ski","startedAt":"2026-09-30T10:00:00Z","elapsedTime":1800,"createdAt":"2026-09-30T10:31:00Z",""" +
                """"lapSpeeds":[-4,$speeds],"skiRuns":[{"elapsed":-1,"descent":400}],"cardPreview":"runs"}""",
        )
        val record =
            AtJson.decodeFromString(
                    GetActivity.Output.serializer(),
                    client.get("/xrpc/${GetActivity.method.nsid}?uri=at://$bob/${Nsid.FEED_ACTIVITY}/3kski").bodyAsText(),
                )
                .activity
                .record
        val served = assertNotNull(record.lapSpeeds)
        assertEquals(ActivityRecord.MAX_PREVIEW, served.size)
        assertEquals(0L, served.first(), "nothing negative")
        assertEquals(listOf(SkiRun(0, descent = 400)), record.skiRuns)
        assertEquals(CardPreview.RUNS, record.cardPreview)
    }
}
