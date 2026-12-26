package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.SeenRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.Serializable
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
    fun readsWhoDidSomething() {
        val post = """{"${'$'}type":"${Nsid.NOTIFICATION_LIST_NOTIFICATIONS}#postSubject","uri":"at://did:plc:a/p/1","author":$ERIN}"""
        val json =
            """{"items":[{"reason":"repost","at":"2026-12-23T09:20:00Z","subject":$post,"people":{"accounts":[$ERIN],"count":2}}],""" +
                """"seenAt":"2026-12-22T00:00:00Z"}"""
        val output = AtJson.decodeFromString(ListNotifications.Output.serializer(), json)
        val item = output.items.single()
        assertEquals(NotificationReason.REPOST, item.reason)
        assertNull(item.comment)
        assertNull(item.text)
        assertEquals(2, item.people?.count)
        assertEquals("did:plc:erin", item.people?.accounts?.single()?.did?.value)
        assertEquals(
            output,
            AtJson.decodeFromJsonElement(
                ListNotifications.Output.serializer(),
                AtJson.encodeToJsonElement(ListNotifications.Output.serializer(), output),
            ),
        )
    }

    @Test
    fun readsWhatClubsTell() {
        val json =
            """{"items":[],"seenAt":"2026-12-22T00:00:00Z","clubs":{"updates":[{"change":"cancelled",""" +
                """"uri":"at://did:plc:c/${Nsid.CALENDAR_EVENT}/3ke","club":"did:plc:c","clubName":"LPR","name":"Dawn patrol",""" +
                """"startsAt":"2026-12-26T13:30:00Z","endsAt":"2026-12-26T15:30:00Z","timeZone":"America/Denver",""" +
                """"at":"2026-12-23T09:20:00Z","moreDates":4,"isNew":true}],"approved":[{"did":"did:plc:c","handle":"c.test",""" +
                """"displayName":"LPR","sports":[],"kind":"club","joinPolicy":"approval","visibility":"public","memberCount":3,""" +
                """"access":"full"}]}}"""
        val output = AtJson.decodeFromString(ListNotifications.Output.serializer(), json)
        val update = output.clubs?.updates?.single()
        assertEquals(ClubEventChange.CANCELLED, update?.change)
        assertEquals(4, update?.moreDates)
        assertEquals(listOf("did:plc:c"), output.clubs?.approved?.map { it.did.value })
        assertEquals(AtJson.parseToJsonElement(json), AtJson.encodeToJsonElement(ListNotifications.Output.serializer(), output))
        val unread = """{"count":1,"any":true,"waitingClubs":2}"""
        val counted = AtJson.decodeFromString(GetUnreadCount.Output.serializer(), unread)
        assertEquals(2, counted.waitingClubs)
        assertEquals(AtJson.parseToJsonElement(unread), AtJson.encodeToJsonElement(GetUnreadCount.Output.serializer(), counted))
    }

    @Test
    fun readsATextThatMentions() {
        val defs = Nsid.NOTIFICATION_LIST_NOTIFICATIONS
        val erin = """{"did":"did:plc:erin","handle":"erin.test"}"""
        fun item(subject: String) =
            AtJson.decodeFromString(
                NotificationItem.serializer(),
                """{"reason":"mention","at":"2026-12-23T09:20:00Z","subject":$subject,"text":{"author":$erin,"text":"@alice.test hi"}}""",
            )
        val report =
            item("""{"${'$'}type":"$defs#reportSubject","uri":"at://did:plc:erin/r/1","place":"at://did:plc:x/s/1","placeName":"Wiggly"}""")
        assertNull(report.comment)
        assertEquals("@alice.test hi", report.text?.text)
        assertEquals("Wiggly", assertIs<NotificationSubject.Report>(report.subject).placeName)
        val bio = item("""{"${'$'}type":"$defs#profileSubject","account":$erin}""")
        assertEquals("erin.test", assertIs<NotificationSubject.Profile>(bio.subject).account.handle.value)
        val club = item("""{"${'$'}type":"$defs#clubSubject","club":"did:plc:c","clubName":"LPR"}""")
        assertEquals("LPR", assertIs<NotificationSubject.Club>(club.subject).clubName)
    }

    /** `listNotifications#item` as clients released before texts were listed read it: a comment on every one. */
    @Serializable
    private data class ItemBeforeTexts(val reason: String, val comment: CommentView, val subject: NotificationSubject, val at: Instant)

    @Test
    fun aPageOfCommentsReadsAsItDidBeforeTextsWereListed() {
        val author = """"author":{"did":"did:plc:dan","handle":"dan.test"}"""
        val type = "${Nsid.NOTIFICATION_LIST_NOTIFICATIONS}#postSubject"
        val item = item("mention", """{"${'$'}type":"$type","uri":"at://did:plc:dan/p/1",$author}""")
        val served = AtJson.encodeToString(NotificationItem.serializer(), item)
        val read = AtJson.decodeFromString(ItemBeforeTexts.serializer(), served)
        assertEquals(item.comment, read.comment)
        assertEquals(item.subject, read.subject)
        assertFalse("\"text\":{" in served)
    }

    @Test
    fun keepsWhatItDoesNotKnow() {
        val later = item("reaction", """{"${'$'}type":"app.activitytracker.notification.later#reportSubject","uri":"at://x/y/z"}""")
        assertEquals("reaction", later.reason)
        assertIs<NotificationSubject.Unknown>(later.subject)
    }

    private companion object {
        const val ERIN = """{"did":"did:plc:erin","handle":"erin.test"}"""
    }
}
