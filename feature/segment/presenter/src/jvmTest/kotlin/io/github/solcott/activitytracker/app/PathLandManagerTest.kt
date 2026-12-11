package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.segment.PathEvent
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.runTest

/** A trail's land manager on the Trail page (clubs/organization-accounts): the organization's name over its club's. */
class PathLandManagerTest : PathPresenterTestBase() {
    @Test
    fun aLandManagersLinkedClubShowsUnderTheOrganizationAndLeadsTheCard() = runTest {
        val county =
            TrailClubView(
                Did("did:plc:slcoparks"),
                handle = Handle("slcoparks.example.com"),
                displayName = "SLCo Parks Trails",
                org =
                    OrganizationView(
                        Did("did:plc:slco"),
                        handle = Handle("slco.gov"),
                        kind = OrganizationKind.LAND_MANAGER,
                        displayName = "Salt Lake County",
                        domain = Handle("slco.gov"),
                        organizationClass = OrganizationClass.GOVERNMENT,
                    ),
            )
        val draper = TrailClubView(Did("did:plc:draper"), handle = Handle("drapertrails.org"), displayName = "Draper Trail Alliance")
        val closed =
            StewardStatus(
                OfficialTrailState.CLOSED,
                setAt = Clock.System.now() - 1.days,
                update = AtUri("at://did:plc:slcoparks/${Nsid.CLUB_TRAIL_UPDATE}/3k"),
            )
        val open =
            StewardStatus(
                OfficialTrailState.OPEN,
                setAt = Clock.System.now() - 1.days,
                update = AtUri("at://did:plc:draper/${Nsid.CLUB_TRAIL_UPDATE}/3k"),
            )
        output =
            GetPath.Output(
                anns.copy(landManager = TrailStewardship(county, status = closed), stewardship = TrailStewardship(draper, status = open)),
                segments = listOf(stretch, wholeRide, wholeRun),
            )
        rollUp = null
        val screen = PathScreen(anns.uri.value)
        val navigator = FakeNavigator(screen)
        test(screen, navigator) {
            val loaded = awaitUntil { it.path != null && it.conditions != null }
            val manager = assertNotNull(loaded.landManager)
            assertEquals("Salt Lake County", manager.name)
            assertEquals("slco.gov", manager.domain)
            assertEquals(OrganizationClass.GOVERNMENT, manager.organizationClass)
            assertEquals("Draper Trail Alliance", loaded.steward?.name)
            // The land manager's closure leads the card, under the organization's name.
            val line = assertNotNull(loaded.conditions!!.steward).lines.single()
            assertTrue(line.closed)
            assertTrue("Salt Lake County" in line.source.toString())
            loaded.eventSink(PathEvent.OpenClub(manager.club))
            assertEquals(ClubScreen("did:plc:slcoparks"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
