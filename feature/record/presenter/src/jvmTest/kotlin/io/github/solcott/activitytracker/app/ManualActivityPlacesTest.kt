package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.record.ActivityTypeEvent
import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.record.CragSource
import io.github.solcott.activitytracker.app.record.CragStripTexts
import io.github.solcott.activitytracker.app.record.DiveEvent
import io.github.solcott.activitytracker.app.record.ManualActivityEvent
import io.github.solcott.activitytracker.app.record.ManualActivityPresenter
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityState
import io.github.solcott.activitytracker.app.record.TankGas
import io.github.solcott.activitytracker.app.record.TicksEvent
import io.github.solcott.activitytracker.app.record.VenueEvent
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.app.site.CreateRouteScreen
import io.github.solcott.activitytracker.app.site.PickedRoute
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityVenueView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VisitedCragView
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What the sport brings to Add activity (record/manual-entry): Crag, Routes, Venue, Dive site and Sets, saved with the activity. */
class ManualActivityPlacesTest {
    private val fixture = SessionTestFixture()
    private val leftFlank = fixture.site("leftflank", "Left Flank")
    private val driveBy = fixture.site("driveby", "Drive-By Crag")
    private val pool = venue("northwest", "Northwest Aquatics", VenueFacility.POOL)
    private val rink = venue("lakeside", "Lakeside Ice", VenueFacility.ICE_RINK)
    private val burrito = route("burrito", "Breakfast Burrito", driveBy)
    private val bathtub = route("bathtub", "To Defy the Laws of Tradition", leftFlank)

    private val climb = ActivityType(Sport.CLIMB)
    private val poolSwim = ActivityType(Sport.SWIM, SubSport.POOL)

    private fun venue(rkey: String, name: String, facility: String) =
        fixture.site(rkey, name, SiteKind.VENUE, SiteVenue(facilities = listOf(facility)))

    private fun SiteView.basic() = SiteViewBasic(uri, kind = kind, name = record.name)

    private fun route(rkey: String, name: String, crag: SiteView) =
        RouteView(
            uri = AtUri.of(crag.creator.did, Nsid.FEED_ROUTE, rkey),
            cid = Cid("bafyroute$rkey"),
            creator = crag.creator,
            record =
                RouteRecord(
                    crag = StrongRef(crag.uri, crag.cid),
                    name = name,
                    style = "sport",
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = crag.record.createdAt,
                ),
            crag = crag.basic(),
            ascents = 0,
            climbers = 0,
        )

    @Composable
    private fun Form(repos: SessionTestFixture.Repos, navigator: FakeNavigator): ManualActivityState =
        ManualActivityPresenter(
            navigator,
            repos.activities,
            repos.units,
            repos.typeChoices,
            repos.gearChoices,
            repos.defaults,
            Clock.System,
            repos.auth,
            repos.photoReminder,
            repos.mentions,
            repos.feed,
            repos.sites,
            repos.routes,
            fixture.routePicks,
            repos.venuePicks,
            fixture.locator,
            repos.segmentPrefs,
        )

    /** The type picker's sink, from the first state whose defaults have loaded. */
    private var choice: (ActivityTypeEvent) -> Unit = {}

    private suspend fun ReceiveTurbine<ManualActivityState>.choose(type: ActivityType): ManualActivityState {
        choice(ActivityTypeEvent.Select(type))
        return awaitUntil { it.type.selected == type }
    }

    private fun ManualActivityState.tier(category: String): String? =
        visibility.categories.firstOrNull { it.category == category }?.visibility

    /** Opens the form as [type], with 45 minutes entered. */
    private fun form(
        type: ActivityType,
        navigator: FakeNavigator = FakeNavigator(ManualActivityScreen),
        test: suspend ReceiveTurbine<ManualActivityState>.(ManualActivityState) -> Unit,
    ) = runTest {
        val repos = fixture.repos()
        presenterTestOf({ Form(repos, navigator) }) {
            choice = awaitUntil { it.visibility.defaults != null }.type.eventSink
            val chosen = choose(type)
            chosen.entry.minutes.setTextAndPlaceCursorAtEnd("45")
            test(chosen)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private suspend fun ReceiveTurbine<ManualActivityState>.save(
        navigator: FakeNavigator,
        ready: (ManualActivityState) -> Boolean = { true },
    ) {
        awaitUntil { it.canSave && ready(it) }.eventSink(ManualActivityEvent.Save)
        navigator.awaitPop()
    }

    private val activity: JsonObject
        get() = fixture.putRecords.single { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }

    private fun JsonObject.site(field: String): String? = get(field)?.jsonObject?.get("site")?.jsonPrimitive?.content

    /** The strips each sport brings, by Edit's rules; a sport that brings none shows Sport alone. */
    @Test
    fun theStripsFollowTheSport() {
        fun strips(state: ManualActivityState) =
            listOfNotNull(
                "crag".takeIf { state.crag != null },
                "routes".takeIf { state.ticks != null },
                "venue".takeIf { state.venue != null },
                "site".takeIf { state.details.diveSite != null },
                "dive".takeIf { state.entry.dive != null },
                "sets".takeIf { state.sets != null },
            )
        val expected =
            mapOf(
                climb to listOf("crag", "routes", "venue"),
                ActivityType(Sport.CLIMB, SubSport.BOULDERING) to listOf("crag", "routes", "venue"),
                ActivityType(Sport.CLIMB, SubSport.INDOOR) to listOf("crag", "venue"),
                poolSwim to listOf("venue"),
                ActivityType(Sport.ICE_SKATE) to listOf("venue"),
                ActivityType(Sport.RUN, SubSport.INDOOR_TRACK) to listOf("venue"),
                ActivityType(Sport.DIVE) to listOf("site", "dive"),
                ActivityType(Sport.DIVE, SubSport.APNEA) to listOf("site", "dive"),
                ActivityType(Sport.DIVE, SubSport.POOL) to listOf("venue", "site", "dive"),
                ActivityType(Sport.STRENGTH) to listOf("sets"),
                ActivityType(Sport.RUN, SubSport.TRAIL) to emptyList(),
                ActivityType(Sport.RIDE) to emptyList(),
            )
        form(climb) { first ->
            assertTrue(first.crag?.noneChosen == true && first.venue?.noneChosen == true && first.ticks?.ticks?.isEmpty() == true)
            for ((type, strips) in expected) {
                val shown = if (type == climb) first else choose(type)
                assertEquals(strips, strips(shown), "$type")
            }
        }
    }

    /** feed/dive-editor, A dive from a paper logbook: its figures are on the record beside its site, and Dive data isn't offered. */
    @Test
    fun aDivesFiguresAreSavedWithItsSite() {
        val navigator = FakeNavigator(ManualActivityScreen)
        form(ActivityType(Sport.DIVE), navigator) { chosen ->
            assertNotNull(chosen.details.diveSite).setTextAndPlaceCursorAtEnd("Blue Hole")
            val dive = assertNotNull(chosen.entry.dive)
            dive.maxDepth.text.setTextAndPlaceCursorAtEnd("30.2")
            dive.eventSink(DiveEvent.AddTank)
            awaitUntil { it.entry.dive?.sheet != null }.entry.dive?.eventSink?.invoke(DiveEvent.GasPicked(TankGas.EAN32))
            awaitUntil { state -> state.entry.dive?.sheet?.gases.orEmpty().any { it.selected && it.gas == TankGas.EAN32 } }
                .entry
                .dive
                ?.eventSink
                ?.invoke(DiveEvent.Confirm)
            val typed = awaitUntil { it.entry.dive?.tanks?.size == 1 && it.entry.dive?.maxDepthCentimeters == 3_020L }
            assertNull(typed.tier(DetailCategory.DIVE), "a typed summary is as visible as the dive")
            assertTrue(typed.canSave)
            typed.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
        }
        val saved = activity.getValue("dive").jsonObject
        assertEquals("Blue Hole", saved.getValue("site").jsonPrimitive.content)
        assertEquals("3020", saved.getValue("maxDepth").jsonPrimitive.content)
        assertEquals("32", saved.getValue("gases").jsonArray.single().jsonObject.getValue("oxygen").jsonPrimitive.content)
    }

    /** feed/dive-editor: a figure past its limit holds the save back and is named in the bar. */
    @Test
    fun aDiveFigurePastItsLimitHoldsTheSave() =
        form(ActivityType(Sport.DIVE)) { chosen ->
            chosen.entry.dive?.maxDepth?.text?.setTextAndPlaceCursorAtEnd("900")
            val wrong = awaitUntil { it.entry.dive?.maxDepth?.problem != null }
            assertFalse(wrong.canSave)
            assertEquals(AppText.named("entry_check", AppText.named("dive_name_max_depth")), wrong.entry.blocked)
        }

    /** Yesterday's climb: her crags by visits, the pick, a route ticked, all saved in one go. */
    @Test
    fun aClimbIsSavedWithItsCragAndRoutes() {
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12), VisitedCragView(driveBy, visits = 3))
        fixture.servedCragRoutes[leftFlank.uri.value] = listOf(bathtub)
        val navigator = FakeNavigator(ManualActivityScreen)
        form(climb, navigator) { _ ->
            val listed = assertNotNull(awaitUntil { it.crag?.yours?.isNotEmpty() == true }.crag)
            assertEquals(listOf("Left Flank" to 12, "Drive-By Crag" to 3), listed.yours.map { it.name to it.visits })
            assertTrue(listed.nearby.isEmpty())
            listed.eventSink(CragEvent.Pick(leftFlank.uri.value))
            val picked = awaitUntil { it.crag?.chosen != null && it.tier(DetailCategory.MAP) != null }
            assertEquals(
                AppText.named("crag_strip_chosen", AppText.written("Left Flank")),
                CragStripTexts.summary(assertNotNull(picked.crag)),
            )
            assertNull(picked.tier(DetailCategory.TICKS), "no route yet")
            tick(bathtub)
            val ticked = awaitUntil { it.ticks?.ticks?.size == 1 && it.tier(DetailCategory.TICKS) != null && it.canSave }
            // One save for a double tap.
            ticked.eventSink(ManualActivityEvent.Save)
            ticked.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
        }
        assertEquals(leftFlank.uri.value, activity.site("crag"))
        val saved = activity.getValue("ticks").jsonArray.single().jsonObject
        assertEquals(TickResult.REDPOINT, saved.getValue("result").jsonPrimitive.content)
        assertEquals(bathtub.cid.value, saved.getValue("route").jsonObject.getValue("cid").jsonPrimitive.content)
    }

    /** Ticks [route] as a redpoint from the chosen crag's list. */
    private suspend fun ReceiveTurbine<ManualActivityState>.tick(route: RouteView) {
        awaitUntil { it.ticks != null }.ticks?.eventSink?.invoke(TicksEvent.OpenAdd)
        val listed = awaitUntil { state -> state.ticks?.add?.cragRoutes.orEmpty().any { it.uri == route.uri } }
        listed.ticks?.eventSink?.invoke(TicksEvent.PickRoute(route.uri.value))
        awaitUntil { it.ticks?.sheet != null }.ticks?.eventSink?.invoke(TicksEvent.ChooseResult(TickResult.REDPOINT))
        awaitUntil { it.ticks?.sheet?.result == TickResult.REDPOINT }.ticks?.eventSink?.invoke(TicksEvent.Confirm)
    }

    /** Private map: the crag starts at the athlete's Map default and is only in the space of that tier. */
    @Test
    fun aPrivateMapKeepsTheCragOutOfThePublicRecord() {
        fixture.activityDefaults = """{"visibility":"public","details":{"map":"self"}}"""
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12))
        val navigator = FakeNavigator(ManualActivityScreen)
        form(climb, navigator) { chosen ->
            assertNull(chosen.tier(DetailCategory.MAP), "nothing for Map to hold yet")
            awaitUntil { it.crag?.yours?.isNotEmpty() == true }.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank.uri.value))
            val picked = awaitUntil { it.tier(DetailCategory.MAP) != null }
            assertEquals(Visibility.SELF, picked.tier(DetailCategory.MAP))
            assertEquals(Visibility.SELF, picked.venue?.audience, "the Venue row shows Map's audience")
            save(navigator)
        }
        assertFalse("crag" in activity)
        val (tier, details) = fixture.spacePuts.single { (_, record) -> "crag" in record }
        assertEquals(Visibility.SELF, tier)
        assertEquals(leftFlank.uri.value, details.site("crag"))
    }

    /** Never been to a crag: None and the search only. */
    @Test
    fun withNoVisitsTheStripListsNoCrags() =
        form(climb) { _ ->
            val crag = assertNotNull(awaitUntil { it.crag?.loading == false }.crag)
            assertTrue(crag.yours.isEmpty() && crag.nearby.isEmpty())
            assertNull(CragStripTexts.listedTitle(crag))
        }

    /** Changed and changed back: the pick is as it was. */
    @Test
    fun changingTheSportBackShowsThePickAgain() {
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12))
        form(climb) { _ ->
            awaitUntil { it.crag?.yours?.isNotEmpty() == true }.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank.uri.value))
            awaitUntil { it.tier(DetailCategory.MAP) != null }
            choose(ActivityType(Sport.HIKE))
            assertNull(awaitUntil { it.tier(DetailCategory.MAP) == null }.crag)
            choose(climb)
            val back = assertNotNull(awaitUntil { it.crag?.chosen != null && it.tier(DetailCategory.MAP) != null }.crag)
            assertEquals("Left Flank", back.chosen?.name)
            assertEquals(CragSource.Pick, back.source)
        }
    }

    /** Saved as another sport: what the hidden strip held isn't saved, and Map is no longer offered. */
    @Test
    fun aHiddenStripsPickIsntSaved() {
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12))
        val navigator = FakeNavigator(ManualActivityScreen)
        form(climb, navigator) { _ ->
            awaitUntil { it.crag?.yours?.isNotEmpty() == true }.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank.uri.value))
            awaitUntil { it.tier(DetailCategory.MAP) != null }
            choose(ActivityType(Sport.HIKE))
            save(navigator) { it.tier(DetailCategory.MAP) == null }
        }
        assertFalse("crag" in activity)
    }

    /** None is no pick here: there's no track for it to overrule. */
    @Test
    fun noneStoresNothing() {
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12))
        val navigator = FakeNavigator(ManualActivityScreen)
        form(climb, navigator) { _ ->
            awaitUntil { it.crag?.yours?.isNotEmpty() == true }.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank.uri.value))
            awaitUntil { it.crag?.chosen != null }.crag?.eventSink?.invoke(CragEvent.Pick(null))
            awaitUntil { it.crag?.noneChosen == true }.venue?.eventSink?.invoke(VenueEvent.Pick(null))
            save(navigator) { it.tier(DetailCategory.MAP) == null }
        }
        assertFalse("crag" in activity)
        assertFalse("venue" in activity)
    }

    /** climbing/route-ticks, Crag changed after ticking: the tick stays, and Add route lists the new crag's routes. */
    @Test
    fun changingTheCragKeepsTheTick() {
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12), VisitedCragView(driveBy, visits = 3))
        fixture.servedCragRoutes[leftFlank.uri.value] = listOf(bathtub)
        fixture.servedCragRoutes[driveBy.uri.value] = listOf(burrito)
        form(climb) { _ ->
            awaitUntil { it.crag?.yours?.size == 2 }.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank.uri.value))
            awaitUntil { it.crag?.chosen != null }
            tick(bathtub)
            awaitUntil { it.ticks?.ticks?.size == 1 }.crag?.eventSink?.invoke(CragEvent.Pick(driveBy.uri.value))
            awaitUntil { it.crag?.chosen?.uri == driveBy.uri.value }.ticks?.eventSink?.invoke(TicksEvent.OpenAdd)
            val listed = awaitUntil { state -> state.ticks?.add?.cragRoutes.orEmpty().any { it.uri == burrito.uri } }
            assertEquals(listOf(bathtub.uri), listed.ticks?.ticks?.map { it.route.uri })
        }
    }

    /** sites/venues, Yesterday's swim: her pools with her sessions; the location is read only on the tap, and kept nowhere. */
    @Test
    fun aPoolSwimListsHerPoolsAndAsksForNoLocation() {
        fixture.ownVenues = listOf(ActivityVenueView(pool, sessions = 14), ActivityVenueView(rink, sessions = 2))
        fixture.venuesNearby = listOf(venue("eastside", "Eastside Pool", VenueFacility.POOL))
        val navigator = FakeNavigator(ManualActivityScreen)
        form(poolSwim, navigator) { _ ->
            val venue = assertNotNull(awaitUntil { it.venue?.yours?.isNotEmpty() == true }.venue)
            assertEquals(listOf("Northwest Aquatics" to 14), venue.yours.map { it.name to it.sessions })
            assertNull(venue.trackStart)
            assertTrue(venue.offersAsk)
            assertEquals(0, fixture.locationReads)
            venue.eventSink(VenueEvent.UseLocation)
            assertEquals(listOf("Eastside Pool"), awaitUntil { it.venue?.nearby == VenueNearby.Found }.venue?.near?.map { it.name })
            assertEquals(1, fixture.locationReads)
            venue.eventSink(VenueEvent.Pick(pool.uri.value))
            save(navigator) { it.venue?.chosen != null && it.tier(DetailCategory.MAP) != null }
        }
        assertEquals(pool.uri.value, activity.site("venue"))
        assertTrue(fixture.putRecords.none { "47.6" in it.toString() || "47612" in it.toString() }, "no record holds the location")
    }

    /** sites/venues, Another facility's sport: a pool isn't the skate's venue, and is the swim's again. */
    @Test
    fun aPoolIsntSavedWithASkate() {
        fixture.ownVenues = listOf(ActivityVenueView(pool, sessions = 14), ActivityVenueView(rink, sessions = 2))
        val skate = ActivityType(Sport.ICE_SKATE)
        val navigator = FakeNavigator(ManualActivityScreen)
        form(poolSwim, navigator) { _ ->
            awaitUntil { it.venue?.yours?.isNotEmpty() == true }.venue?.eventSink?.invoke(VenueEvent.Pick(pool.uri.value))
            awaitUntil { it.venue?.chosen != null }
            choose(skate)
            val rinks = assertNotNull(awaitUntil { it.venue?.yours?.any { v -> v.name == "Lakeside Ice" } == true }.venue)
            assertEquals(listOf("Lakeside Ice"), rinks.yours.map { it.name })
            assertTrue(rinks.noneChosen)
            choose(poolSwim)
            assertEquals("Northwest Aquatics", awaitUntil { it.venue?.chosen != null }.venue?.chosen?.name)
            choose(skate)
            save(navigator) { it.venue?.noneChosen == true && it.tier(DetailCategory.MAP) == null }
        }
        assertFalse("venue" in activity)
    }

    /** A dive's site is saved on it. */
    @Test
    fun aDivesSiteIsSaved() {
        val navigator = FakeNavigator(ManualActivityScreen)
        form(ActivityType(Sport.DIVE), navigator) { chosen ->
            assertNotNull(chosen.details.diveSite).setTextAndPlaceCursorAtEnd("Ginnie Springs")
            save(navigator)
        }
        assertEquals("Ginnie Springs", activity.getValue("dive").jsonObject.getValue("site").jsonPrimitive.content)
    }

    /**
     * Nothing typed is lost to another page: a description, two photos and the audience survive Add a missing route, whether it hands a
     * route back, which opens its tick sheet, or not.
     */
    @Test
    fun aTripToAddAMissingRouteKeepsTheForm() = runTest {
        for (added in listOf(true, false)) tripToAddARoute(added)
    }

    /** Add activity while it shows, or null while another page is on top of it. */
    private data class Shown(val form: ManualActivityState?) : CircuitUiState

    private suspend fun ReceiveTurbine<Shown>.awaitForm(ready: (ManualActivityState) -> Boolean): ManualActivityState =
        assertNotNull(awaitUntil { it.form?.let(ready) == true }.form)

    private suspend fun tripToAddARoute(added: Boolean) {
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12))
        val repos = fixture.repos()
        val navigator = FakeNavigator(ManualActivityScreen)
        val retained = RetainedStateRegistry()
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides retained, LocalSaveableStateRegistry provides saveable) {
                Shown(if (shown) Form(repos, navigator) else null)
            }
        }) {
            awaitForm { it.visibility.defaults != null }.type.eventSink(ActivityTypeEvent.Select(climb))
            val listed = awaitForm { it.crag?.yours?.isNotEmpty() == true }
            listed.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank.uri.value))
            listed.details.description.setTextAndPlaceCursorAtEnd("Windy at the top")
            val photo = PickedPhoto(ByteString(1, 2, 3), "image/webp", width = 3, height = 4)
            listed.details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(photo, photo)))
            listed.visibility.eventSink(VisibilityEvent.ActivityChanged(Visibility.FOLLOWERS))
            val filled = awaitForm {
                it.crag?.chosen != null && it.details.media.size == 2 && it.visibility.activity == Visibility.FOLLOWERS
            }
            filled.ticks?.eventSink?.invoke(TicksEvent.OpenAdd)
            awaitForm { it.ticks?.add != null }.ticks?.eventSink?.invoke(TicksEvent.AddMissing)
            assertEquals(leftFlank.uri.value, (navigator.awaitNextScreen() as CreateRouteScreen).crag)

            val saved = saveable.performSave()
            retained.saveAll()
            shown = false
            awaitUntil { it.form == null }
            if (added) {
                val ref = StrongRef(AtUri.of(fixture.did, Nsid.FEED_ROUTE, "3kcrack"), TicksChange.PENDING_ROUTE_CID)
                val view = RouteViewBasic(uri = ref.uri, crag = leftFlank.basic(), name = "Crack Attack", style = "trad")
                fixture.routePicks.pick(PickedRoute(leftFlank.uri.value, ref, view, added = true))
            }
            saveable = SaveableStateRegistry(saved) { true }
            shown = true

            val back = awaitForm { !added || it.ticks?.sheet != null }
            assertEquals("Windy at the top", back.details.description.text.toString())
            assertEquals(2, back.details.media.size)
            assertEquals(Visibility.FOLLOWERS, back.visibility.activity)
            assertEquals("Left Flank", back.crag?.chosen?.name)
            assertEquals(climb, back.type.selected)
            assertEquals("Crack Attack".takeIf { added }, back.ticks?.sheet?.route?.name)
            // What answers after coming back, the defaults and lists, leaves it alone too.
            back.visibility.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.MAP, Visibility.SELF))
            val changed = awaitForm { it.tier(DetailCategory.MAP) == Visibility.SELF }
            assertEquals(Visibility.FOLLOWERS, changed.visibility.activity)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
