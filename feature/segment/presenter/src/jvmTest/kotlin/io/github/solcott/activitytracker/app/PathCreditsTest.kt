package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.segment.SegmentCredit
import io.github.solcott.activitytracker.app.segment.contentOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.PathCredit
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.test.Test
import kotlin.test.assertEquals

/** segments/path-page: the Trail page credits the path's own source, then each other source of its pieces once. */
class PathCreditsTest {
    private val anns =
        PathView(
            AtUri.of(Did("did:plc:importer"), Nsid.FEED_PATH, "anns"),
            cid = Cid("bafyanns"),
            kind = PathKind.TRAIL,
            name = "Ann's",
            lines =
                (0 until 4).map {
                    SegmentGeometry.encodePolyline(listOf(GeoPoint(44.0 + it * 0.01, -73.0), GeoPoint(44.005 + it * 0.01, -73.0)))
                },
            lengthMeters = 5_000,
            source = "osm",
            license = "ODbL-1.0",
            sports = listOf("run"),
            groupCount = 0,
        )

    private fun credit(piece: Int, attribution: String) =
        PathCredit(listOf(piece), source = "agency", license = "CC-BY-4.0", attribution = attribution)

    @Test
    fun otherSourcesAreCreditedAfterThePathsOwnEachOnce() {
        val path =
            anns.copy(
                credits =
                    listOf(credit(1, "USDA Forest Service"), credit(2, "Draper City GIS Division"), credit(3, "Draper City GIS Division")),
            )
        val content = contentOf(GetPath.Output(path, segments = emptyList()), sport = null)
        assertEquals(SegmentCredit.OpenStreetMap("ODbL-1.0"), content.credit)
        assertEquals(
            listOf(SegmentCredit.Agency("CC-BY-4.0", "USDA Forest Service"), SegmentCredit.Agency("CC-BY-4.0", "Draper City GIS Division")),
            content.otherCredits.toList(),
        )
    }

    @Test
    fun aPathWithoutCreditsHasNoOthers() {
        assertEquals(
            emptyList<SegmentCredit>(),
            contentOf(GetPath.Output(anns, segments = emptyList()), sport = null).otherCredits.toList(),
        )
    }
}
