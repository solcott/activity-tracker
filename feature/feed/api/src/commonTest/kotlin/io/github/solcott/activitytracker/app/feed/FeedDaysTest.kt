package io.github.solcott.activitytracker.app.feed

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SportCount
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** feed/feed-cards: the timeline's day headers, over each day's first item, never going back to a day already passed. */
class FeedDaysTest {
    private val now = Instant.parse("2026-06-01T18:00:00Z")
    private val zone = TimeZone.of("America/Denver")

    private fun item(batch: String, at: String): TimelineItem =
        ImportCardView(
            author = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test")),
            batch = batch,
            count = 5,
            earliestStartedAt = Instant.parse(at),
            latestStartedAt = Instant.parse(at),
            sports = listOf(SportCount("ride", count = 5)),
            postedAt = Instant.parse(at),
        )

    private fun plan(vararg items: TimelineItem) = FeedDays.of(items.toList(), { (it as ImportCardView).batch }, now, zone)

    private fun headers(vararg items: TimelineItem): Map<String, AppText> {
        val plan = plan(*items)
        return items.map { (it as ImportCardView).batch }.mapNotNull { key -> plan.header(key)?.let { key to it } }.toMap()
    }

    @Test
    fun eachDaysFirstItemGetsItsHeader() =
        assertEquals(
            mapOf("a" to AppText.named("start_today"), "c" to AppText.named("start_yesterday")),
            headers(
                item("a", "2026-06-01T15:00:00Z"),
                item("b", "2026-06-01T14:00:00Z"),
                item("c", "2026-05-31T15:00:00Z"),
            ),
        )

    @Test
    fun aLaterDayStaysUnderTheHeaderAboveIt() =
        assertEquals(
            setOf("a"),
            headers(item("a", "2026-05-31T15:00:00Z"), item("b", "2026-06-01T15:00:00Z")).keys,
        )

    /** A card repeats its day only where the header above it names another one. */
    @Test
    fun onlyItemsOfTheHeadersOwnDaySitUnderIt() {
        val plan = plan(item("a", "2026-05-31T15:00:00Z"), item("b", "2026-05-31T14:00:00Z"), item("c", "2026-06-01T15:00:00Z"))
        assertEquals(listOf(true, true, false), listOf("a", "b", "c").map(plan::isUnderOwnDay))
    }

    @Test
    fun daysAreReadInTheViewersZone() =
        // 03:00 UTC on June 1 is still May 31 in Denver.
        assertEquals(AppText.named("start_yesterday"), headers(item("a", "2026-06-01T03:00:00Z"))["a"])
}
