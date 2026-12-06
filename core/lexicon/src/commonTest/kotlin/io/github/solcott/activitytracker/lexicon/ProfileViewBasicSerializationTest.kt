package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.LatestActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** `actor.defs#profileViewBasic`'s person-row fields (graph/people-lists): all optional, absent when unset. */
class ProfileViewBasicSerializationTest {
    @Test
    fun personRowFieldsRoundTrip() {
        val view =
            ProfileViewBasic(
                did = Did("did:plc:bob"),
                handle = Handle("bob.test"),
                sports = listOf("ride", "run"),
                viewer = ProfileViewerState(following = AtUri("at://did:plc:alice/app.activitytracker.graph.follow/3k")),
                latestActivity =
                    LatestActivity(
                        uri = AtUri("at://did:plc:bob/app.activitytracker.feed.activity/3l"),
                        sport = "ride",
                        distance = 42_000,
                        startedAt = Instant.parse("2026-11-29T08:00:00Z"),
                    ),
            )
        val json = AtJson.encodeToJsonElement(ProfileViewBasic.serializer(), view).jsonObject
        val latest = json.getValue("latestActivity").jsonObject
        assertEquals("42000", latest["distance"]?.jsonPrimitive?.content)
        assertEquals("2026-11-29T08:00:00Z", latest["startedAt"]?.jsonPrimitive?.content)
        assertEquals(view, AtJson.decodeFromJsonElement(ProfileViewBasic.serializer(), json))
    }

    @Test
    fun unsetFieldsAreAbsent() {
        val json =
            AtJson.encodeToJsonElement(
                ProfileViewBasic.serializer(),
                ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test")),
            )
        assertFalse("sports" in json.jsonObject)
        assertFalse("viewer" in json.jsonObject)
        assertFalse("latestActivity" in json.jsonObject)
    }

    @Test
    fun latestActivityWithoutStartOmitsIt() {
        val latest = LatestActivity(uri = AtUri("at://did:plc:bob/app.activitytracker.feed.activity/3l"), sport = "run")
        val json = AtJson.encodeToJsonElement(LatestActivity.serializer(), latest).jsonObject
        assertFalse("startedAt" in json)
        assertFalse("distance" in json)
    }
}
