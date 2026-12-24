package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.SeenRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The Inbox's record and list as `AtJson` writes and reads them (graph/inbox-updates). */
class NotificationSerializationTest {
    @Test
    fun seenRoundTrips() {
        val seen = SeenRecord(seenAt = Instant.parse("2026-12-23T09:20:00.123Z"), updatedAt = Instant.parse("2026-12-23T12:00:00Z"))
        val json = AtJson.encodeToJsonElement(SeenRecord.serializer(), seen).jsonObject
        assertEquals(Nsid.NOTIFICATION_SEEN, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(seen, AtJson.decodeFromJsonElement(SeenRecord.serializer(), json))
    }

    private fun item(reason: String, subject: String) =
        AtJson.decodeFromString(
                ListNotifications.Output.serializer(),
                """{"items":[{"reason":"$reason","at":"2026-12-23T09:20:00Z","subject":$subject,"comment":{""" +
                    """"uri":"at://did:plc:bob/app.activitytracker.feed.comment/3kx","cid":"bafyreib","text":"Nice",""" +
                    """"author":{"did":"did:plc:bob","handle":"bob.test"},"createdAt":"2026-12-23T09:19:00Z"}}],""" +
                    """"seenAt":"2026-12-22T00:00:00Z"}""",
            )
            .items
            .single()

    @Test
    fun readsEachKindOfSubject() {
        val defs = Nsid.NOTIFICATION_LIST_NOTIFICATIONS
        val author = """"author":{"did":"did:plc:dan","handle":"dan.test"}"""
        val activity = item("mention", """{"${'$'}type":"$defs#activitySubject","uri":"at://did:plc:dan/a/1",$author,"sport":"ride"}""")
        assertEquals(NotificationReason.MENTION, activity.reason)
        assertNull(activity.isNew)
        assertNull(assertIs<NotificationSubject.Activity>(activity.subject).title)
        assertIs<NotificationSubject.Post>(
            item("reply", """{"${'$'}type":"$defs#postSubject","uri":"at://did:plc:dan/p/1",$author}""").subject,
        )
        val discussion =
            item("reply", """{"${'$'}type":"$defs#discussionSubject","uri":"at://did:plc:dan/t/1","club":"did:plc:c","clubName":"LPR"}""")
        assertEquals("LPR", assertIs<NotificationSubject.Discussion>(discussion.subject).clubName)
    }

    @Test
    fun keepsWhatItDoesNotKnow() {
        val later = item("reaction", """{"${'$'}type":"app.activitytracker.notification.later#reportSubject","uri":"at://x/y/z"}""")
        assertEquals("reaction", later.reason)
        assertIs<NotificationSubject.Unknown>(later.subject)
    }
}
