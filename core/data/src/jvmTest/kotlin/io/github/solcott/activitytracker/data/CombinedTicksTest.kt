package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.CragChange
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.activity.VenueChange
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.VenuePick
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

/**
 * A combined climb's ticks and picks (feed/combined-activities, climbing/route-ticks, sites/crags, sites/venues): a new combination takes
 * every member's ticks in the order they climbed and the crag and venue of the activity it starts from, each placed by its category; a
 * rebuild keeps what the combined activity has.
 */
class CombinedTicksTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val repo = pds.repo
    private val stored = pds.stored

    private val crag = AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/osm-way-1")
    private val otherCrag = AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/osm-way-2")
    private val gym = AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/osm-way-3")

    private fun tick(n: Int) =
        Tick(
            route = StrongRef(AtUri("at://did:plc:importer/${Nsid.FEED_ROUTE}/osm-node-$n"), Cid("bafyroute$n")),
            result = TickResult.ONSIGHT,
        )

    private fun climb(title: String, start: String) =
        ActivityDraft(
                type = ActivityType(Sport.CLIMB),
                title = title,
                description = null,
                startedAt = Instant.parse(start),
                elapsed = 2.hours,
                distanceMeters = null,
                utcOffsetMinutes = 0,
            )
            .withVisibility(VisibilityChoice.PUBLIC)

    private fun record(place: String, collection: String, rkey: String): JsonObject? = stored[place]?.get("$collection/$rkey")

    private fun view(uri: AtUri) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                AtJson.decodeFromJsonElement(ActivityRecord.serializer(), requireNotNull(record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = Visibility.PUBLIC,
        )

    private fun activity(uri: AtUri): ActivityRecord = view(uri).record

    private fun ticksIn(place: String, collection: String, rkey: String): List<Tick>? =
        record(place, collection, rkey)?.get("ticks")?.let { AtJson.decodeFromJsonElement(ListSerializer(Tick.serializer()), it) }

    @Test
    fun aNewCombinationTakesEveryMembersTicksInTimeOrderAndItsBasesPicks() = runTest {
        val s = pds.session()
        val morning = s.activities.publish(climb("Morning", "2026-12-12T09:00:00Z"))
        val afternoon = s.activities.publish(climb("Afternoon", "2026-12-12T13:00:00Z"))
        s.manager.setVisibility(
            view(afternoon),
            VisibilityChoice.PUBLIC,
            ActivityChanges(ticks = TicksChange(listOf(tick(3))), crag = CragChange(crag.value), venue = VenueChange(gym.value)),
        )
        // The morning's ticks are for followers only, so the combined activity's are too.
        s.manager.setVisibility(
            view(morning),
            VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.TICKS to Visibility.FOLLOWERS)),
            ActivityChanges(ticks = TicksChange(listOf(tick(1), tick(2))), crag = CragChange(otherCrag.value)),
        )
        s.outbox.drain()

        val combined = s.manager.combine(view(afternoon), view(morning))
        val rkey = combined.rkey!!

        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, rkey)!!, "the public record holds no followers' ticks")
        assertEquals(listOf(tick(1), tick(2), tick(3)), ticksIn(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, rkey))
        assertEquals(CragPick(site = crag), activity(combined).crag, "the crag of the activity it starts from")
        assertEquals(VenuePick(site = gym), activity(combined).venue)
    }

    @Test
    fun aRebuildKeepsTheCombinedActivitysTicksAndPicks() = runTest {
        val s = pds.session()
        val morning = s.activities.publish(climb("Morning", "2026-12-12T09:00:00Z"))
        val afternoon = s.activities.publish(climb("Afternoon", "2026-12-12T13:00:00Z"))
        val combined = s.manager.combine(view(afternoon), view(morning))
        s.manager.setVisibility(
            view(combined),
            VisibilityChoice.PUBLIC,
            ActivityChanges(ticks = TicksChange(listOf(tick(7))), crag = CragChange(crag.value), venue = VenueChange(gym.value)),
        )
        s.outbox.drain()

        val evening = s.activities.publish(climb("Evening", "2026-12-12T17:00:00Z"))
        s.manager.combine(view(combined), view(evening))

        val rebuilt = activity(combined)
        assertEquals(listOf(tick(7)), rebuilt.ticks)
        assertEquals(CragPick(site = crag), rebuilt.crag)
        assertEquals(VenuePick(site = gym), rebuilt.venue)
    }
}
