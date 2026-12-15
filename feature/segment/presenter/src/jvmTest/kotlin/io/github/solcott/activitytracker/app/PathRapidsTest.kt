package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.segment.PathEvent
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.RiverView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** A whitewater section's Rapids card beside Along the way, sharing one selection with the map (segments/path-page). */
class PathRapidsTest : PathPresenterTestBase() {
    /** Eleven rapids, then a put-in, a portage and a take-out, in order down a 5 km section. */
    private val alongTheRiver =
        listOf(TestAmenities.view("n0", AmenityKind.PUT_IN, name = "Put-in", along = 10)) +
            (1..11).map { i ->
                TestAmenities.view(
                    "r$i",
                    AmenityKind.RAPID,
                    name = if (i == 8) "Skull" else "Rapid $i",
                    details = AmenityDetails(whitewaterClass = if (i == 8) 4 else 3),
                    along = i * 400,
                )
            } +
            listOf(
                TestAmenities.view("w1", AmenityKind.PORTAGE, along = 3_210),
                TestAmenities.view("n9", AmenityKind.EGRESS, name = "Take-out", along = 4_990),
            )

    private val screen = PathScreen(anns.uri.value)

    private fun section() {
        output = output.copy(path = anns.copy(kind = PathKind.RIVER, river = RiverView(rapidCount = 11)))
        amenities.along = alongTheRiver.sortedBy { it.along }
    }

    @Test
    fun elevenRapids() = runTest {
        section()
        test(screen, FakeNavigator(screen)) {
            val page = awaitUntil { it.rapids != null && it.amenities != null }
            val rapids = assertNotNull(page.rapids)
            assertEquals(AmenityCard.Rapids, rapids.card)
            assertEquals(11, rapids.total)
            assertEquals(5, rapids.shownRows.size)
            assertNotNull(rapids.showAll, "Show all 11")
            val along = assertNotNull(page.amenities)
            assertEquals(listOf("n0", "w1", "n9"), along.rows.map { it.id.substringBefore(':') }, "rapids aren't along the way")
            assertEquals(14, page.amenityMarks.size, "the map draws both cards' marks")
            assertEquals("IV", page.amenityMarks.single { it.id == "r8:rapid" }.numeral)
            assertTrue(page.isRiver)
            assertTrue(page.showsConditions, "a section always has its Conditions card, for its flow")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectingARapidOnTheMap() = runTest {
        section()
        test(screen, FakeNavigator(screen)) {
            val page = awaitUntil { it.rapids != null && it.camera != null }
            val framedBy = page.camera!!.id
            // Skull, the eighth rapid, folded away.
            page.selectMark("r8:rapid")
            val open = awaitUntil { it.rapids?.selected == "r8:rapid" }
            assertTrue(open.rapids!!.expanded, "the Rapids card shows all its rows")
            assertEquals("Skull", open.rapids!!.selectedRow?.title?.let { (it as AppText.Written).text })
            assertTrue(open.camera!!.id > framedBy, "its mark is framed")
            assertNull(open.amenities!!.selected)
            assertFalse(open.amenities!!.expanded, "Along the way keeps its own fold")

            // Opening a put-in along the way closes the rapid: one selection on the page.
            open.selectMark("n0:putIn")
            val putIn = awaitUntil { it.amenities?.selected == "n0:putIn" }
            assertNull(putIn.rapids!!.selected)

            // And a segment row closes both.
            putIn.eventSink(PathEvent.Select(putIn.groups.first().shown.uri))
            val row = awaitUntil { it.selected != null }
            assertNull(row.amenities!!.selected)
            assertNull(row.rapids!!.selected)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTrailHasNoRapidsCard() = runTest {
        amenities.along = listOf(TestAmenities.view("n1", AmenityKind.TRAILHEAD, along = 0))
        test(screen, FakeNavigator(screen)) {
            val page = awaitUntil { it.amenities != null }
            assertNull(page.rapids)
            assertFalse(page.isRiver)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
