package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityEvent
import io.github.solcott.activitytracker.app.segment.PathEvent
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

/** The Trail page's Along the way card and amenity marks (places/amenities, segments/path-page). */
class PathAmenitiesTest : PathPresenterTestBase() {
    private val eight =
        listOf(
            TestAmenities.view("n1", AmenityKind.TRAILHEAD, along = 0),
            TestAmenities.view("n2", AmenityKind.DRINKING_WATER, along = 800),
            TestAmenities.view("n3", AmenityKind.VIEWPOINT, name = "Eagle Point", along = 1_500, off = 160),
            TestAmenities.view("n4", AmenityKind.HUT, along = 2_200),
            TestAmenities.view("n5", AmenityKind.TOILETS, along = 2_900),
            TestAmenities.view("n6", AmenityKind.PARKING, along = 3_400),
            TestAmenities.view("n7", AmenityKind.DRINKING_WATER, lat = 44.50, along = 4_100),
            TestAmenities.view("n8", AmenityKind.PARKING, along = 4_950),
        )

    private val screen = PathScreen(anns.uri.value)

    @Test
    fun trailWithEightAmenities() = runTest {
        amenities.along = eight
        test(screen, FakeNavigator(screen)) {
            val card = assertNotNull(awaitUntil { it.amenities != null }.amenities)
            assertEquals(AmenityCard.AlongTheWay, card.card)
            assertEquals(8, card.total)
            assertEquals(listOf("n1", "n2", "n3", "n4", "n5"), card.shownRows.map { it.id.substringBefore(':') }, "in order from the start")
            assertNotNull(card.showAll, "Show all 8")
            assertEquals(8, card.shownMarks.size, "the map draws every amenity")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun showAll() = runTest {
        amenities.along = eight
        test(screen, FakeNavigator(screen)) {
            awaitUntil { it.amenities != null }.amenities!!.let { it.eventSink(it.showAllEvent) }
            val all = awaitUntil { it.amenities?.expanded == true }.amenities!!
            assertEquals(8, all.shownRows.size)
            assertNull(all.showAll, "no further control")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectingAMarkShowsAllOpensItsRowAndFramesIt() = runTest {
        amenities.along = eight
        test(screen, FakeNavigator(screen)) {
            val card = awaitUntil { it.amenities != null && it.camera != null }
            val framedBy = card.camera!!.id
            val seventh = card.amenities!!.rows[6]
            card.amenities!!.eventSink(card.amenities!!.markEvent(seventh.id))
            val open = awaitUntil { it.amenities?.selected == seventh.id }
            assertTrue(open.amenities!!.expanded, "a row folded away shows all first")
            assertEquals(seventh, open.amenities!!.selectedRow)
            assertTrue(open.amenities!!.shownMarks.single { it.selected }.id == seventh.id, "its mark is the selected one")
            assertNull(open.amenities!!.focus, "the page's own camera frames it")
            // The map had not reported a view yet, so the mark is framed.
            assertTrue(open.camera!!.id > framedBy)

            open.amenities!!.eventSink(AmenityEvent.Select(seventh.id))
            assertNull(awaitUntil { it.amenities?.selected == null }.amenities!!.selectedRow, "selecting it again closes it")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectingASegmentAfterAnAmenity() = runTest {
        amenities.along = eight
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.amenities != null && it.groups.isNotEmpty() }
            loaded.eventSink(PathEvent.Select(loaded.groups.first().shown.uri))
            val row = awaitUntil { it.selected != null }
            row.amenities!!.eventSink(row.amenities!!.selectEvent(row.amenities!!.rows[1]))
            val amenity = awaitUntil { it.amenities?.selected != null }
            assertNull(amenity.selected, "opening an amenity clears the selected segment")

            amenity.eventSink(PathEvent.Select(loaded.groups.first().shown.uri))
            val segment = awaitUntil { it.selected != null }
            assertNull(segment.amenities!!.selected, "selecting a segment closes the amenity")
            assertEquals(loaded.groups.first().shown.uri, segment.selected)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun amenitiesStillLoadingShowNoCard() = runTest {
        amenities.along = eight
        amenities.gate = CompletableDeferred()
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null }
            assertNull(loaded.amenities, "no card while they load")
            amenities.gate!!.complete(Unit)
            assertEquals(8, awaitUntil { it.amenities != null }.amenities!!.total)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun amenitiesThatFailedShowNoCardAndNoError() = runTest {
        amenities.along = null
        rollUp = null
        test(screen, FakeNavigator(screen)) {
            awaitUntil { it.path != null }
            amenities.answered.await()
            testScheduler.runCurrent()
            val latest = expectMostRecentItem()
            assertNull(latest.amenities, "an AppView without the query leaves the card out")
            assertNotNull(latest.path, "and the page shows as before")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
