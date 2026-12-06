package io.github.solcott.activitytracker.app.gear

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GearComponent
import io.github.solcott.activitytracker.lexicon.app.GearMountView
import io.github.solcott.activitytracker.lexicon.app.GearSportTotals
import io.github.solcott.activitytracker.lexicon.app.GearStarting
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.GearUsage
import io.github.solcott.activitytracker.lexicon.app.GearView
import io.github.solcott.activitytracker.lexicon.app.GearYearTotals
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.ZERO
import io.github.solcott.activitytracker.lexicon.app.kinds
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

object GearListSamples {
    private fun totals(distance: Long = 0, movingTime: Long = 0, days: Long = 0, vertical: Long = 0, activities: Long = 1) =
        GearTotals(activities, movingTime = movingTime, distance = distance, elevationGain = 0, elevationLoss = vertical, days = days)

    /** The spec's mixed list: a bike with 3,200 km, skis with 14 days and 41,000 m of vertical, a helmet with 120 hours, new shoes. */
    private val lists =
        GearLists(
            active =
                persistentListOf(
                    GearGroup(
                        GearType.BIKE,
                        persistentListOf(
                            GearRow(
                                "3kgear1",
                                "Gravel bike",
                                GearType.BIKE,
                                null,
                                Visibility.PUBLIC,
                                null,
                                totals = totals(distance = 3_200_000),
                            ),
                        ),
                    ),
                    GearGroup(
                        GearType.SHOES,
                        persistentListOf(
                            GearRow("3kgear2", "Trail shoes", GearType.SHOES, null, Visibility.SELF, null, totals = totals(activities = 0)),
                        ),
                    ),
                    GearGroup(
                        GearType.SKI,
                        persistentListOf(
                            GearRow(
                                "3kgear4",
                                "Powder skis",
                                GearType.SKI,
                                null,
                                Visibility.PUBLIC,
                                null,
                                totals = totals(days = 14, vertical = 41_000),
                            ),
                        ),
                    ),
                    GearGroup(
                        GearType.HELMET,
                        persistentListOf(
                            GearRow(
                                "3kgear5",
                                "Helmet",
                                GearType.HELMET,
                                null,
                                Visibility.FOLLOWERS,
                                null,
                                totals = totals(movingTime = 432_000),
                            ),
                        ),
                    ),
                ),
            retired =
                persistentListOf(
                    GearRow("3kgear3", "Old road bike", GearType.BIKE, "road", Visibility.PUBLIC, null, retired = true),
                    GearRow("3kgear6", "Race flats", GearType.SHOES, null, Visibility.SELF, null, retired = true),
                ),
            collections = persistentListOf(GearCollectionRow("3kcol1", "Race kit", 4), GearCollectionRow("3kcol2", "Dive kit", 3)),
            ignoredSensors = 2,
        )

    val all: Map<String, GearListState>
        get() =
            contentSamples(GearLists(), lists) { GearListState(it, eventSink = {}) } +
                (SampleKind.EMPTY to GearListState(ContentStates.loaded(GearLists()), eventSink = {}))

    /** States the native list is checked in beyond [all]: gear with no collections yet, nothing retired and nothing ignored. */
    val variants: Map<String, GearListState>
        get() =
            mapOf(
                "noCollections" to
                    GearListState(
                        ContentStates.loaded(
                            lists.copy(collections = persistentListOf(), retired = persistentListOf(), ignoredSensors = 0),
                        ),
                        eventSink = {},
                    ),
            )
}

object EditGearSamples {
    /** The day the sample bike was bought, before its first tracked ride. */
    private val acquired = LocalDate(2024, 3, 2)

    private fun state(content: ContentState<Unit>, name: String = "Gravel bike", isNew: Boolean = false) =
        EditGearState(
            content = content,
            isNew = isNew,
            name = textFieldStateOf(name),
            brand = textFieldStateOf("Rivendell"),
            model = textFieldStateOf("Appaloosa"),
            weight = textFieldStateOf("11200"),
            startingDistance = textFieldStateOf("2000"),
            startingTime = textFieldStateOf(),
            units = UnitSystem.Metric,
            notes = textFieldStateOf(),
            type = GearType.BIKE,
            types = GearType.all.toImmutableList(),
            kind = "gravel",
            kinds = GearType.kinds(GearType.BIKE).toImmutableList(),
            sports = persistentListOf(Sport.RIDE),
            visibility = Visibility.PUBLIC,
            acquiredOn = acquired,
            retiredOn = null,
            photo = null,
            nameMissing = name.isBlank(),
            saving = false,
            confirmingDelete = false,
            approvesFollowers = false,
            error = null,
            mountedOn = null,
            collections =
                persistentListOf(
                    GearCollectionChoice("3kcol1", "Race kit", member = true),
                    GearCollectionChoice("3kcol2", "Winter", member = false),
                ),
            eventSink = {},
        )

    /** Chain #4, mounted on the gravel bike since 1 July. */
    val mounted: EditGearState
        get() =
            state(ContentStates.loaded(Unit), name = "Chain #4")
                .copy(
                    type = GearType.COMPONENT,
                    kinds = GearType.kinds(GearType.COMPONENT).toImmutableList(),
                    kind = "chain",
                    mountedOn = GearMountedOn(GearSamples.uri.value, "Gravel bike", LocalDate(2026, 7, 1)),
                )

    val all: Map<String, EditGearState>
        get() =
            mapOf(
                SampleKind.LOADING to state(ContentStates.loading(Unit), name = ""),
                SampleKind.FAILED to state(ContentStates.failed(Unit), name = ""),
                SampleKind.LOADED to state(ContentStates.loaded(Unit)),
                SampleKind.INVALID to state(ContentStates.loaded(Unit), name = ""),
                "new" to
                    state(ContentStates.loaded(Unit), name = "", isNew = true)
                        .copy(nameMissing = false, named = false, changes = GearChange.of(setOf(GearPart.Maker, GearPart.Starting))),
                "oneChange" to
                    state(ContentStates.loaded(Unit), name = "Appaloosa").copy(changes = GearChange.of(setOf(GearPart.NameAndNotes))),
            )

    /**
     * States the form is checked in beyond [all]: [mounted] retired with a saved photo, a retired item, an athlete on imperial units,
     * saving and a save that failed because the server couldn't be reached (each with a rename unsaved), Retire waiting on an unsaved
     * change, the question before dropping it, and the question before deleting.
     */
    val variants: Map<String, EditGearState>
        get() =
            mapOf(
                "mountedRetired" to
                    mounted.copy(
                        retiredOn = LocalDate(2026, 9, 1),
                        acquiredOn = LocalDate(2026, 6, 20),
                        photo = GearPhoto.Saved("https://example.com/chain.webp"),
                        visibility = Visibility.FOLLOWERS,
                    ),
                "retired" to state(ContentStates.loaded(Unit)).copy(retiredOn = LocalDate(2026, 9, 1)),
                "imperial" to state(ContentStates.loaded(Unit)).copy(units = UnitSystem.Imperial),
                "saving" to
                    state(ContentStates.loaded(Unit), name = "Appaloosa")
                        .copy(saving = true, changes = GearChange.of(setOf(GearPart.NameAndNotes))),
                "saveFailed" to
                    state(ContentStates.loaded(Unit), name = "Appaloosa")
                        .copy(
                            error = UiError(UiError.Kind.SaveGear, DataError.Network),
                            changes = GearChange.of(setOf(GearPart.NameAndNotes)),
                        ),
                "saveWaiting" to state(ContentStates.loaded(Unit)).copy(saveWaiting = true),
                "retireWaits" to state(ContentStates.loaded(Unit)).copy(changes = GearChange.of(setOf(GearPart.Sports))),
                "confirmDiscard" to
                    state(ContentStates.loaded(Unit)).copy(changes = GearChange.of(setOf(GearPart.Sports)), confirmDiscard = true),
                "confirmingDelete" to state(ContentStates.loaded(Unit)).copy(confirmingDelete = true),
            )
}

object GearSamples {
    val uri = Fixed.uri(Fixed.ALICE, Nsid.GEAR_ITEM, "3kgear1")
    private val chain3 =
        GearView(Fixed.uri(Fixed.ALICE, Nsid.GEAR_ITEM, "3kchain3"), name = "Chain #3", type = GearType.COMPONENT, kind = "chain")
    private val chain4 =
        GearView(Fixed.uri(Fixed.ALICE, Nsid.GEAR_ITEM, "3kchain4"), name = "Chain #4", type = GearType.COMPONENT, kind = "chain")

    private val totals =
        GearTotals(activities = 42, movingTime = 180_000, distance = 1_200_000, elevationGain = 14_200, elevationLoss = 13_900, days = 38)

    private fun share(activities: Long, km: Long, days: Long) =
        totals.copy(
            activities = activities,
            movingTime = totals.movingTime * activities / totals.activities,
            distance = km * 1_000,
            elevationGain = totals.elevationGain * activities / totals.activities,
            elevationLoss = totals.elevationLoss * activities / totals.activities,
            days = days,
        )

    /**
     * Alice's gravel bike, bought used with 2,000 km on it, then 1,200 km over 42 rides from 2024 to 2026, on gravel and road: 3,200 km in
     * all (the ledger's spec scenario).
     */
    val page =
        GearPage(
            gear = GearView(uri, name = "Gravel bike", type = GearType.BIKE, kind = "gravel", brand = "Rivendell", model = "Appaloosa"),
            usage =
                GearUsage(
                    totals = totals.copy(distance = totals.distance + 2_000_000),
                    bySport =
                        listOf(
                            GearSportTotals(Sport.RIDE, totals = share(activities = 30, km = 840, days = 28), subSport = "gravel"),
                            GearSportTotals(Sport.RIDE, totals = share(activities = 12, km = 360, days = 10), subSport = "road"),
                        ),
                    byYear =
                        listOf(
                            GearYearTotals(2026, totals = share(activities = 15, km = 440, days = 14)),
                            GearYearTotals(2025, totals = share(activities = 17, km = 480, days = 15)),
                            GearYearTotals(2024, totals = share(activities = 10, km = 280, days = 9)),
                        ),
                    starting = GearStarting(distance = 2_000_000),
                ),
            retired = false,
            isOwner = true,
            visibility = Visibility.PUBLIC,
        )

    /** [page] with Chain #4 mounted now and Chain #3 before it. */
    val pageWithParts: GearPage
        get() =
            page.copy(
                components =
                    persistentListOf(
                        GearComponent(
                            chain4,
                            from = Instant.parse("2026-07-01T00:00:00Z"),
                            totals = share(activities = 8, km = 220, days = 8),
                        ),
                    ),
                previous =
                    persistentListOf(
                        GearComponent(
                            chain3,
                            from = Instant.parse("2025-03-01T00:00:00Z"),
                            totals = share(activities = 24, km = 700, days = 22),
                            to = Instant.parse("2026-07-01T00:00:00Z"),
                        ),
                    ),
            )

    /** Chain #3's page: the bike it was mounted on, with the dates. */
    val chainPage: GearPage
        get() =
            page.copy(
                gear = chain3,
                usage = GearUsage(share(activities = 24, km = 700, days = 22), bySport = emptyList(), byYear = emptyList()),
                components = persistentListOf(),
                previous = persistentListOf(),
                mounts =
                    persistentListOf(
                        GearMountView(page.gear, from = Instant.parse("2025-03-01T00:00:00Z"), to = Instant.parse("2026-07-01T00:00:00Z")),
                    ),
            )

    /** Chain #4's page: mounted on the bike since 1 July. */
    val mountedChainPage: GearPage
        get() =
            page.copy(
                gear = chain4,
                usage = GearUsage(share(activities = 8, km = 220, days = 8), bySport = emptyList(), byYear = emptyList()),
                mounts = persistentListOf(GearMountView(page.gear, from = Instant.parse("2026-07-01T00:00:00Z"))),
            )

    /** Powder skis: 41,000 m of vertical over 14 days in two seasons, which the ledger leads with. */
    val skisPage: GearPage
        get() {
            val day = GearTotals(activities = 1, movingTime = 18_000, distance = 15_000, elevationGain = 0, elevationLoss = 2_900, days = 1)
            fun days(n: Long) =
                day.copy(
                    activities = n,
                    movingTime = day.movingTime * n,
                    distance = day.distance * n,
                    elevationLoss = 41_000 * n / 14,
                    days = n,
                )
            return GearPage(
                gear =
                    GearView(
                        Fixed.uri(Fixed.ALICE, Nsid.GEAR_ITEM, "3kgear4"),
                        name = "Powder skis",
                        type = GearType.SKI,
                        brand = "Black Crows",
                    ),
                usage =
                    GearUsage(
                        totals = days(14).copy(elevationLoss = 41_000),
                        bySport = listOf(GearSportTotals(Sport.SKI, totals = days(14).copy(elevationLoss = 41_000))),
                        byYear = listOf(GearYearTotals(2026, totals = days(9)), GearYearTotals(2025, totals = days(5))),
                    ),
                retired = false,
                isOwner = true,
                visibility = Visibility.PUBLIC,
            )
        }

    /** Trail shoes run in only in 2026: no year bars and no sport rows. */
    val shoesPage: GearPage
        get() {
            val runs =
                GearTotals(activities = 9, movingTime = 32_400, distance = 86_000, elevationGain = 1_900, elevationLoss = 1_900, days = 9)
            return GearPage(
                gear =
                    GearView(
                        Fixed.uri(Fixed.ALICE, Nsid.GEAR_ITEM, "3kgear2"),
                        name = "Trail shoes",
                        type = GearType.SHOES,
                        kind = "trail",
                    ),
                usage =
                    GearUsage(
                        runs,
                        bySport = listOf(GearSportTotals(Sport.RUN, totals = runs)),
                        byYear = listOf(GearYearTotals(2026, totals = runs)),
                    ),
                retired = false,
                isOwner = true,
                visibility = Visibility.SELF,
            )
        }

    /** [page] without breakdowns, so a page of activities and its footer fit on screen. */
    private val compact: GearPage
        get() = page.copy(usage = page.usage.copy(bySport = page.usage.bySport.take(1), byYear = page.usage.byYear.take(1)))

    val activities: ImmutableList<ActivityView> =
        persistentListOf(
            fakeActivity("3kride2", record = fakeActivityRecord(title = "Gravel loop")),
            fakeActivity("3kride1", record = fakeActivityRecord(title = "Morning Ride")),
        )

    private fun state(
        content: ContentState<GearPage?>,
        activities: PagedState<ActivityView, Unit> = PagedStates.end(this.activities, Unit),
    ) =
        GearState(
            content = content,
            activities = activities,
            viewerDid = Fixed.ALICE.value,
            collections = if (content.data?.isOwner == true) collections else persistentListOf(),
        )

    private val collections =
        persistentListOf(
            GearCollectionChoice("3kcol1", "Race kit", member = true),
            GearCollectionChoice("3kcol2", "Winter", member = false),
        )

    val all: Map<String, GearState>
        get() =
            contentSamples<GearPage?, GearState>(null, pageWithParts) {
                state(it, if (it.data == null) PagedStates.loading() else PagedStates.end(activities, Unit))
            } +
                (SampleKind.EMPTY to
                    state(
                        ContentStates.loaded(page.copy(usage = GearUsage(GearTotals.ZERO, bySport = emptyList(), byYear = emptyList()))),
                        PagedStates.end(emptyList(), Unit),
                    )) +
                ("linked" to linked)

    /** The owner's page with the devices and profile linked to the item (gear/gear-sensors). */
    val linked: GearState
        get() =
            state(ContentStates.loaded(compact), PagedStates.end(emptyList(), Unit))
                .copy(
                    linkedSensors =
                        persistentListOf(
                            LinkedSensor("meter", "SRAM", "1052", serialTail = "3426"),
                            LinkedSensor("strap", "Garmin", "HRM 200", weak = true),
                        ),
                    linkedProfiles = persistentListOf("ROAD"),
                )

    /**
     * The next page of activities loading, below a page without breakdowns. Not in [all]: like the activity page's comments, the list
     * starts below the fold, where the conformance test can't see its footer.
     */
    val loadingMore: GearState
        get() = state(ContentStates.loaded(compact), PagedStates.loadingMore(activities.take(1), Unit))

    /** Skis, led by their vertical. */
    val skis: GearState
        get() = state(ContentStates.loaded(skisPage), PagedStates.end(emptyList(), Unit))

    /** Shoes with one year and one sport: the hero and figures alone. */
    val shoes: GearState
        get() = state(ContentStates.loaded(shoesPage), PagedStates.end(emptyList(), Unit))

    /** Chain #4's page, naming the bike it's on now. */
    val mountedChain: GearState
        get() = state(ContentStates.loaded(mountedChainPage), PagedStates.end(emptyList(), Unit))

    /** A follower's view of the bike: no Edit, no visibility. */
    val follower: GearState
        get() = state(ContentStates.loaded(page.copy(isOwner = false, visibility = null)))

    /** The owner's bike with its components. */
    val components: GearState
        get() = state(ContentStates.loaded(pageWithParts))

    /** A follower's view of the bike's components: nothing to manage. */
    val componentsFollower: GearState
        get() = state(ContentStates.loaded(pageWithParts.copy(isOwner = false, visibility = null)))

    /** Chain #3's page, with the bike it was mounted on. */
    val chain: GearState
        get() = state(ContentStates.loaded(chainPage))

    /** The owner choosing a chain to replace Chain #4 with. */
    val replacing: GearState
        get() =
            state(ContentStates.loaded(pageWithParts))
                .copy(
                    picker =
                        GearMountPicker(
                            persistentListOf(
                                GearMountCandidate("3kchain5", "Chain #5", GearType.COMPONENT, "chain"),
                                GearMountCandidate("3kmeter", "Power meter", GearType.COMPONENT, "powerMeter"),
                            ),
                            replacing = pageWithParts.components.first(),
                        ),
                )

    /** An item the viewer may not see. */
    val notFound: GearState
        get() = GearState(notFound = true, activities = PagedStates.loading(), viewerDid = Fixed.BOB.value)

    /** The owner choosing the day Chain #4 came off. */
    val unmounting: GearState
        get() = state(ContentStates.loaded(pageWithParts)).copy(unmounting = pageWithParts.components.first())

    /** A mount change that would have made a loop, shown by Components. */
    val mountFailed: GearState
        get() = state(ContentStates.loaded(pageWithParts)).copy(error = UiError(UiError.Kind.MountLoop))

    /** A mount change saving: Mount a component and each component's actions wait. */
    val mountSaving: GearState
        get() = state(ContentStates.loaded(pageWithParts)).copy(mountSaving = true)

    /** The owner choosing a component to mount, with none of their other gear mountable. */
    val mountingNone: GearState
        get() = state(ContentStates.loaded(page)).copy(picker = GearMountPicker(persistentListOf()))

    /** The states [all] leaves out, by name: what the owner and others see beyond loading, for previews and snapshots. */
    val variants: Map<String, GearState>
        get() =
            mapOf(
                "linked" to linked,
                "skis" to skis,
                "shoes" to shoes,
                "mountedChain" to mountedChain,
                "loadingMore" to loadingMore,
                "follower" to follower,
                "components" to components,
                "componentsFollower" to componentsFollower,
                "chain" to chain,
                "replacing" to replacing,
                "mountingNone" to mountingNone,
                "unmounting" to unmounting,
                "mountFailed" to mountFailed,
                "mountSaving" to mountSaving,
                "notFound" to notFound,
            )
}

object GearCollectionSamples {
    private val members =
        persistentListOf(
            GearRow("3kreg", "Regulator", GearType.DIVE_GEAR, "regulator", Visibility.PUBLIC, null),
            GearRow("3ksuit", "Wetsuit", GearType.WETSUIT, "fullsuit", Visibility.SELF, null, retired = true),
            GearRow("3kfins", "Fins", GearType.DIVE_GEAR, "fins", Visibility.PUBLIC, null),
        )
    private val detail = GearCollectionDetail("Dive kit", "Cold water setup", members)

    val all: Map<String, GearCollectionState>
        get() =
            contentSamples(GearCollectionDetail(), detail) { GearCollectionState(it, eventSink = {}) } +
                (SampleKind.EMPTY to GearCollectionState(ContentStates.loaded(GearCollectionDetail("Winter training")), eventSink = {}))

    /**
     * States the native page is checked in beyond [all], kept apart so the shared screenshot set stays as it is: the collection being
     * deleted, a delete that failed because the server couldn't be reached, and the question before deleting.
     */
    val variants: Map<String, GearCollectionState>
        get() =
            mapOf(
                "deleting" to GearCollectionState(ContentStates.loaded(detail), deleting = true, eventSink = {}),
                "deleteFailed" to
                    GearCollectionState(
                        ContentStates.loaded(detail),
                        error = UiError(UiError.Kind.DeleteGearCollection, DataError.Network),
                        eventSink = {},
                    ),
                "confirmingDelete" to GearCollectionState(ContentStates.loaded(detail), confirmingDelete = true, eventSink = {}),
            )
}

object EditGearCollectionSamples {
    private val members =
        persistentListOf(
            GearRow("3ktarmac", "Tarmac", GearType.BIKE, "road", Visibility.PUBLIC, null),
            GearRow("3khelmet", "Aero helmet", GearType.HELMET, "timeTrial", Visibility.PUBLIC, null),
            GearRow("3kshoes", "Race shoes", GearType.SHOES, "cycling", Visibility.SELF, null),
        )
    private val others = persistentListOf(GearRow("3kpower", "Power meter", GearType.COMPONENT, "powerMeter", Visibility.SELF, null))

    private fun state(content: ContentState<Unit>, name: String = "Race kit", withMembers: Boolean = true, isNew: Boolean = false) =
        EditGearCollectionState(
            content = content,
            isNew = isNew,
            name = textFieldStateOf(name),
            notes = textFieldStateOf(),
            members = if (withMembers) members else persistentListOf(),
            others = others,
            nameMissing = name.isBlank() && withMembers,
            eventSink = {},
        )

    val all: Map<String, EditGearCollectionState>
        get() =
            mapOf(
                SampleKind.LOADING to state(ContentStates.loading(Unit), name = "", withMembers = false),
                SampleKind.FAILED to state(ContentStates.failed(Unit), name = "", withMembers = false),
                SampleKind.LOADED to state(ContentStates.loaded(Unit)),
                SampleKind.INVALID to state(ContentStates.loaded(Unit), name = ""),
                "new" to state(ContentStates.loaded(Unit), name = "", withMembers = false, isNew = true).copy(named = false),
                "reordered" to state(ContentStates.loaded(Unit)).copy(changes = GearChange.of(setOf(GearPart.Items))),
            )

    /**
     * States the native form is checked in beyond [all], kept apart so the shared screenshot set stays as it is: a collection at its limit,
     * one holding every item the athlete has, saving, and a save that failed because the server couldn't be reached.
     */
    val variants: Map<String, EditGearCollectionState>
        get() =
            mapOf(
                "full" to state(ContentStates.loaded(Unit)).copy(full = true),
                "nothingToAdd" to state(ContentStates.loaded(Unit)).copy(others = persistentListOf()),
                "saving" to state(ContentStates.loaded(Unit)).copy(saving = true),
                "saveFailed" to state(ContentStates.loaded(Unit)).copy(error = UiError(UiError.Kind.SaveGearCollection, DataError.Network)),
            )
}

object IgnoredSensorsSamples {
    private val ignored: ImmutableList<LinkedSensor> =
        persistentListOf(
            LinkedSensor("edge", "Garmin", "Edge 840", serialTail = "2071"),
            LinkedSensor("strap", "Polar", "H10", weak = true),
        )

    val all: Map<String, IgnoredSensorsState>
        get() = contentSamples<ImmutableList<LinkedSensor>, IgnoredSensorsState>(persistentListOf(), ignored) { IgnoredSensorsState(it) }

    /**
     * States the native page is checked in beyond [all], kept apart so the shared screenshot set stays as it is: nothing ignored, and an
     * un-ignore that failed because the server couldn't be reached.
     */
    val variants: Map<String, IgnoredSensorsState>
        get() =
            mapOf(
                "nothingIgnored" to IgnoredSensorsState(ContentStates.loaded(persistentListOf())),
                "unignoreFailed" to
                    IgnoredSensorsState(ContentStates.loaded(ignored), error = UiError(UiError.Kind.SaveGearLinks, DataError.Network)),
            )
}
