package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** `actor.clubPrefs` and `feed.activity#clubsHidden` as `AtJson` writes and reads them (clubs/club-feed). */
class ClubFeedRecordsTest {
    @Test
    fun clubPrefsRoundTrip() {
        val prefs =
            ClubPrefsRecord(
                updatedAt = Instant.parse("2026-12-03T12:00:00Z"),
                hideByDefault = true,
                hiddenClubs = listOf(Did("did:plc:lonepeak")),
                listedClubs = listOf(Did("did:plc:draperdirt")),
            )
        val json = AtJson.encodeToJsonElement(ClubPrefsRecord.serializer(), prefs).jsonObject
        assertEquals(Nsid.ACTOR_CLUB_PREFS, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(prefs, AtJson.decodeFromJsonElement(ClubPrefsRecord.serializer(), json))
    }

    @Test
    fun clubPrefsWithNeitherChoiceOmitsThem() {
        val json =
            AtJson.encodeToJsonElement(ClubPrefsRecord.serializer(), ClubPrefsRecord(updatedAt = Instant.parse("2026-12-03T12:00:00Z")))
                .jsonObject
        assertFalse("hideByDefault" in json)
        assertFalse("hiddenClubs" in json)
        assertFalse("listedClubs" in json, "listed in no club until chosen")
    }

    @Test
    fun clubsHiddenIsOmittedUntilSet() {
        val text =
            """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"run","startedAt":"2026-12-03T07:00:00Z","elapsedTime":60,""" +
                """"createdAt":"2026-12-03T08:00:00Z"}"""
        val absent = AtJson.decodeFromString(ActivityRecord.serializer(), text)
        assertNull(absent.clubsHidden)
        assertFalse("clubsHidden" in AtJson.encodeToJsonElement(ActivityRecord.serializer(), absent).jsonObject)
        val hidden = absent.copy(clubsHidden = true)
        assertEquals(
            hidden,
            AtJson.decodeFromJsonElement(ActivityRecord.serializer(), AtJson.encodeToJsonElement(ActivityRecord.serializer(), hidden)),
        )
    }
}
