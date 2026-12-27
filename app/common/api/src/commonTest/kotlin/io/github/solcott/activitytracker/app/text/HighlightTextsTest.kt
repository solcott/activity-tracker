package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.app.Highlight
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The words of an activity's highlights (feed/activity-highlights): the card's one line and the page's story. */
class HighlightTextsTest {
    /** The strings these tests read, in English, by name. */
    private val strings =
        object : TextSource {
            override fun string(name: String, args: List<String>): String? {
                val form =
                    when (name) {
                        "segment_pr" -> "PR"
                        "highlight_time" -> "%1 in %2"
                        "highlight_distance_pr" -> "%1 PR in %2"
                        "highlight_distance_prs" -> "%1 PRs"
                        "highlight_segment_pr" -> "PR on %1"
                        "highlight_hardest_send" -> "New hardest send"
                        "highlight_first_time_on" -> "First time on %1"
                        "highlight_more" -> "%1 more"
                        "text_list_pair" -> "%1, %2"
                        "text_and_pair" -> "%1 and %2"
                        "goal_mark_distance_1609" -> "1 mile"
                        "goal_mark_distance_5000" -> "5 km"
                        "goal_mark_distance_10000" -> "10 km"
                        "goal_mark_distance_21098" -> "Half marathon"
                        "goal_mark_distance_42195" -> "Marathon"
                        "highlight_distance_21098" -> "half marathon"
                        else -> return null
                    }
                return args.foldIndexed(form) { i, text, arg -> text.replace("%${i + 1}", arg) }
            }

            override fun plural(name: String, quantity: Int, args: List<String>): String = "${args.single()} $name"

            override fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String = ""

            override fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String = ""
        }

    private fun read(text: AppText?) = text?.resolve(strings)

    private fun pr(distance: Int, seconds: Int) = Highlight(HighlightKind.DISTANCE_PR, distance = distance, seconds = seconds)

    private fun visit(name: String) = Highlight(HighlightKind.FIRST_VISIT, name = name, siteKind = SiteKind.SUMMIT)

    private val fiveKm = pr(5_000, 1_300)
    private val mile = pr(1_609, 402)

    private fun line(vararg highlights: Highlight) = HighlightTexts.line(highlights.toList())

    /** Badge, words, more and spoken of the line of [highlights]. */
    private fun parts(vararg highlights: Highlight): List<String?> =
        line(*highlights).let { listOf(read(it?.badge), read(it?.words), read(it?.more), read(it?.spoken)) }

    @Test
    fun theLongestDistanceLeadsAndTheRestAreCounted() {
        assertEquals(
            listOf("PR", "5 km in 21:40", "3 more", "5 km PR in 21:40, 3 more"),
            parts(fiveKm, mile, Highlight(HighlightKind.SEGMENT_PR, count = 2)),
        )
        assertEquals(listOf("PR", "5 km in 21:40", null, "5 km PR in 21:40"), parts(fiveKm))
    }

    @Test
    fun oneSegmentIsNamedAndMoreAreCountedOnTheLineItself() {
        assertEquals(
            listOf("PR", "Rattler", null, "PR on Rattler"),
            parts(Highlight(HighlightKind.SEGMENT_PR, count = 1, name = "Rattler")),
        )
        assertEquals(
            listOf("PR", "3 logbook_segments", "1 more", "3 logbook_segment_prs, 1 more"),
            parts(Highlight(HighlightKind.SEGMENT_PR, count = 3), visit("Guardsman Pass")),
        )
    }

    @Test
    fun aHardestSendIsItsBadgeAloneAndAFirstVisitHasNone() {
        assertEquals(
            listOf("New hardest send", null, null, "New hardest send"),
            parts(Highlight(HighlightKind.HARDEST_SEND, boulder = false)),
        )
        assertEquals(
            listOf(null, "First time on Mount Olympus", null, "First time on Mount Olympus"),
            parts(visit("Mount Olympus")),
        )
    }

    @Test
    fun noHighlightNoLineAndAnUnknownKindIsSkipped() {
        assertNull(HighlightTexts.line(null))
        assertNull(line())
        assertNull(line(Highlight("longestRide")))
        assertNull(line(Highlight(HighlightKind.DISTANCE_PR, distance = 5_000)))
        assertNull(line(Highlight(HighlightKind.FIRST_VISIT)))
        assertEquals(listOf("PR", "5 km in 21:40", null, "5 km PR in 21:40"), parts(Highlight("longestRide"), fiveKm))
    }

    @Test
    fun theStoryNamesEachDistance() {
        assertEquals("5 km PR in 21:40", read(HighlightTexts.distancePrs(listOf(fiveKm))))
        assertEquals("10 km, 5 km and 1 mile PRs", read(HighlightTexts.distancePrs(listOf(pr(10_000, 2_700), fiveKm, mile))))
        assertEquals(
            "Marathon, half marathon and 10 km PRs",
            read(HighlightTexts.distancePrs(listOf(pr(42_195, 13_000), pr(21_098, 6_300), pr(10_000, 2_700)))),
        )
        assertNull(HighlightTexts.distancePrs(listOf(visit("Mount Olympus"))))
    }

    @Test
    fun theStoryNamesOneFirstVisitAndCountsMore() {
        assertEquals("First time on Mount Olympus", read(HighlightTexts.firstVisits(listOf(fiveKm, visit("Mount Olympus")))))
        assertEquals("2 highlight_first_times", read(HighlightTexts.firstVisits(listOf(visit("A"), visit("B")))))
        assertNull(HighlightTexts.firstVisits(listOf(fiveKm)))
    }

    @Test
    fun aRouteAndABoulderAreOneHardestSendInTheStory() {
        val both = listOf(false, true).map { Highlight(HighlightKind.HARDEST_SEND, boulder = it) }
        assertEquals("New hardest send", read(HighlightTexts.hardestSend(both)))
        assertEquals("1 more", read(HighlightTexts.line(both)?.more))
        assertNull(HighlightTexts.hardestSend(listOf(fiveKm)))
    }
}
