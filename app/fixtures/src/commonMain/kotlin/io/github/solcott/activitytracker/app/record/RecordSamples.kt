package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.activityfile.ExportKind
import io.github.solcott.activitytracker.activityfile.SkipReason
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.calendar.DateRange
import io.github.solcott.activitytracker.app.calendar.RangePick
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.DetailSection
import io.github.solcott.activitytracker.app.detail.ZoneRows
import io.github.solcott.activitytracker.app.detail.ZoneTime
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.edit.EditMedia
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.sensors.SensorsSheet
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.activity.CombineCue
import io.github.solcott.activitytracker.data.training.ThresholdChange
import io.github.solcott.activitytracker.data.training.ZoneName
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.SensorType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Threshold
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.GpsSignal
import io.github.solcott.activitytracker.location.RecordingState
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

private val typeField: ActivityTypeField
    get() =
        ActivityTypeField(
            ActivityType(Sport.RIDE),
            persistentListOf(ActivityType(Sport.RIDE), ActivityType(Sport.RUN), ActivityType(Sport.WALK)),
        )

object RecordSamples {
    private val route: RouteMap?
        get() = RouteMap.of(Fixed.POLYLINE, key = "recording:sample")

    private val position: GeoPoint?
        get() = TrackMath.decodePolylineOrNull(Fixed.POLYLINE)?.lastOrNull()

    private fun state(status: RecordingState.Status, signal: GpsSignal = GpsSignal.Good): RecordState {
        val idle = status == RecordingState.Status.Idle
        return RecordState(
            status = status,
            elapsed = if (idle) 0.minutes else 42.minutes,
            distanceMeters = if (idle) 0.0 else 15_300.0,
            movingSeconds = if (idle) 0 else 2_400,
            elevationGainMeters = if (idle) 0.0 else 180.0,
            maxSpeedMps = if (idle) 0.0 else 11.4,
            type = typeField,
            title = textFieldStateOf(),
            hasPermission = true,
            saving = false,
            error = null,
            signal = signal,
            route = if (idle) null else route,
            position = position,
            lapSeconds = if (idle) 0 else 2_520,
            lapDistanceMeters = if (idle) 0.0 else 15_300.0,
            maxPhotos = MAX_PHOTOS,
            details = details(),
            eventSink = {},
        )
    }

    private fun details(media: Int = 0) =
        ActivityDetailsFields(
            textFieldStateOf(),
            diveSite = null,
            media = List(media) { EditMedia.Picked(FormSamples.pickedPhoto) }.toImmutableList(),
            maxMedia = MAX_PHOTOS,
            eventSink = {},
        )

    private val laps =
        persistentListOf(
            LapRow(3, 312, 1_020.0, current = true),
            LapRow(2, 1_204, 7_100.0, current = false),
            LapRow(1, 1_004, 7_180.0, current = false),
        )

    private val recording: RecordState
        get() = state(RecordingState.Status.Recording)

    private val withPhotos: RecordState
        get() =
            recording.copy(
                photoCount = 2,
                photoMarks = persistentListOf(PhotoMark(1, requireNotNull(position))),
                details = details(media = 2),
            )

    /** The Save step of a paused gravel ride with its title, description, gear and categories, and the two photos taken on the way. */
    private val saveStep: RecordState
        get() =
            state(RecordingState.Status.Paused)
                .copy(
                    type = ActivityTypeField(ActivityType(Sport.RIDE, SubSport.GRAVEL), typeField.quickTypes),
                    title = textFieldStateOf("Gravel loop"),
                    details = details(media = 2).copy(description = textFieldStateOf("Dusty climbs, then a tailwind home.")),
                    photoCount = 2,
                    visibility = FormSamples.visibility,
                    gear = FormSamples.gear,
                    finishing = true,
                    saveStep = true,
                )

    /** The last stretch of the sample route, amber on the map as the segment the athlete is on. */
    private val onSegmentRoute: RouteMap?
        get() {
            val points = TrackMath.decodePolylineOrNull(Fixed.POLYLINE).orEmpty()
            return RouteMap.of(
                Fixed.POLYLINE,
                key = "recording:sample",
                highlight = SegmentGeometry.toPrecision5(points.takeLast(maxOf(2, points.size / 3))),
            )
        }

    /** 1.2 km into a 2.0 km climb after 4:02, level with a 6:43 best estimated at that point. */
    private val climb =
        LiveSegmentCard("Corner Canyon Climb", alongMeters = 1_200.0, lengthMeters = 2_000.0, elapsedSeconds = 242, gapSeconds = -12)

    private val doneRows =
        doneSegmentRows(
            listOf(
                DoneSegmentRow("lower-rush", "Lower Rush", seconds = 134, bestSeconds = 152),
                DoneSegmentRow("clarks", "Clark's to Ann's", seconds = 302, bestSeconds = null),
            ),
        )

    private val onSegment: RecordState
        get() = recording.copy(route = onSegmentRoute, segments = LiveSegmentsField(current = climb))

    /** 42 minutes of a ride in five heart rate zones, mostly Aerobic and Tempo, in Tempo now. */
    private val zones: LiveZonesField
        get() =
            LiveZonesField(
                ZoneRows.of(
                        listOf(
                            ZoneTime("1", ZoneName.Recovery, 0, 129, 240),
                            ZoneTime("2", ZoneName.Aerobic, 130, 145, 1_140),
                            ZoneTime("3", ZoneName.Tempo, 146, 159, 960),
                            ZoneTime("4", ZoneName.SubThreshold, 160, 171, 180),
                            ZoneTime("5", ZoneName.SuperThreshold, 172, null, 0),
                        ),
                        DetailSection.HeartRate,
                    )
                    .toImmutableList(),
                current = 2,
            )

    /** A strap connected and read for the whole ride. */
    private val connectedHeart: HeartField
        get() = HeartField(HeartSensorStatus.Connected, bpm = 152, average = 141, max = 171, lapAverage = 149, zones = zones)

    /** Recording with the strap connected: its rate in the pill, and a Heart rate tile in Max speed's place. */
    private val withHeart: RecordState
        get() = recording.copy(heart = connectedHeart, tiles = RecordTexts.defaultTilesWithHeart)

    val all: Map<String, RecordState>
        get() =
            mapOf(
                // Ready with a fix: the sport chips and Start.
                SampleKind.LOADED to state(RecordingState.Status.Idle),
                // Ready before a fix: Start waits, Start without GPS beside it.
                "searching" to state(RecordingState.Status.Idle, GpsSignal.Searching).copy(position = null),
                "recording" to recording,
                "weak" to state(RecordingState.Status.Recording, GpsSignal.Weak),
                "lost" to state(RecordingState.Status.Recording, GpsSignal.Lost),
                "laps" to recording.copy(laps = laps, lapSeconds = 312, lapDistanceMeters = 1_020.0),
                "photoTaken" to withPhotos.copy(photoJustTaken = 1),
                "paused" to state(RecordingState.Status.Paused),
                // Offered back after the app was killed mid-ride.
                "recovered" to state(RecordingState.Status.Paused).copy(recovered = true),
                "saveFailed" to recording.copy(saveFailed = true),
                "finishing" to withPhotos.copy(finishing = true),
                "saveStep" to saveStep,
                // On a segment: its card takes the figures' place and its line is amber on the map.
                "onSegment" to onSegment,
                // Pulled up: the live segment, then those done on this ride.
                "segments" to onSegment.copy(segments = LiveSegmentsField(current = climb, done = doneRows)),
                // A segment just finished: its time leads for a few seconds.
                // Heart rate (record/sensors): connected, connecting, dropped out mid-ride, and paired with no zones set.
                "heartRate" to withHeart,
                "heartConnecting" to recording.copy(heart = HeartField(HeartSensorStatus.Connecting)),
                "heartLost" to withHeart.copy(heart = connectedHeart.copy(status = HeartSensorStatus.Lost, bpm = null)),
                "heartNoZones" to withHeart.copy(heart = connectedHeart.copy(zones = null, zonesMissing = true)),
                // The pill tapped: the Sensors sheet over Record.
                "sensorsOpen" to withHeart.copy(sensorsSheet = SensorsSheet),
                "segmentDone" to
                    recording.copy(
                        segments =
                            LiveSegmentsField(
                                done = doneRows,
                                justDone = DoneSegmentRow("climb", "Corner Canyon Climb", seconds = 391, bestSeconds = 403),
                            ),
                    ),
            )

    /**
     * The states beyond these the native screen draws: before location access is given and once it was refused, saving the ride, a refused
     * save, a run, and the photo limit reached.
     */
    val variants: Map<String, RecordState>
        get() =
            mapOf(
                "noPermission" to state(RecordingState.Status.Idle, GpsSignal.Searching).copy(hasPermission = false, position = null),
                "locationRefused" to
                    state(RecordingState.Status.Idle, GpsSignal.Searching)
                        .copy(hasPermission = false, locationRefused = true, position = null),
                "saving" to saveStep.copy(saving = true),
                "finishFailed" to saveStep.copy(error = UiError(UiError.Kind.SaveRecording)),
                // A save the PDS refused for a permission the session lacks: the notice with Sign in again.
                "permissionsSignInAgain" to saveStep.copy(error = UiError(UiError.Kind.PermissionsSignInAgain)),
                "run" to recording.copy(type = ActivityTypeField(ActivityType(Sport.RUN), typeField.quickTypes)),
                "photosFull" to recording.copy(photoCount = MAX_PHOTOS),
                // A segment the athlete has never ridden: the distance to go instead of a gap.
                // Saving a ride with a strap no gear is linked to yet: it's offered as gear.
                "saveStepNewStrap" to
                    saveStep.copy(
                        heart = connectedHeart,
                        newDevices =
                            NewDevicesFields(
                                cards =
                                    persistentListOf(
                                        NewDeviceCard(
                                            "hrm",
                                            "Garmin",
                                            "HRM-Pro",
                                            recorder = false,
                                            sensorKind = SensorType.HEART_RATE,
                                            serialTail = "4410",
                                            type = GearType.SENSOR,
                                            kind = "heartRate",
                                        ),
                                    ),
                            ),
                    ),
                "onSegmentFirstTime" to onSegment.copy(segments = LiveSegmentsField(current = climb.copy(gapSeconds = null))),
            )

    private const val MAX_PHOTOS = 10
}

object ManualActivitySamples {
    private fun manualDetails(description: String = "", photos: Int = 0) =
        ActivityDetailsFields(
            textFieldStateOf(description),
            diveSite = null,
            media = List(photos) { EditMedia.Picked(FormSamples.pickedPhoto) }.toImmutableList(),
            maxMedia = 10,
            eventSink = {},
        )

    private fun state(entry: EntryFields, error: UiError? = null, visibility: VisibilityFields = VisibilityFields()) =
        ManualActivityState(
            type = typeField,
            title = textFieldStateOf("Evening Ride"),
            details = manualDetails(),
            entry = entry,
            saving = false,
            error = error,
            visibility = visibility,
            eventSink = {},
        )

    /** An evening ride just done, its distance and time typed. */
    private val ride: EntryFields
        get() =
            EntrySamples.empty.copy(
                minutes = textFieldStateOf("55"),
                durationSeconds = 3_300,
                needsDuration = false,
                distance = EntryFigureField(textFieldStateOf("24.5")),
                distanceMeters = 24_500,
                rate = AppText.named("unit_speed_kmh", AppText.written("26.7")),
            )

    private fun run(entry: EntryFields) =
        state(entry).copy(type = ActivityTypeField(ActivityType(Sport.RUN), typeField.quickTypes), title = textFieldStateOf("Morning Run"))

    val all: Map<String, ManualActivityState>
        get() =
            mapOf(
                SampleKind.LOADED to state(ride),
                SampleKind.INVALID to state(EntrySamples.empty),
                // On a PDS without Spaces: the picker is Public and says why, and a save the session thought it could make was refused.
                "spacesUnsupported" to
                    state(
                        ride,
                        UiError(UiError.Kind.SpacesUnsupported),
                        VisibilityFields(canChoose = false, spacesUnsupported = true),
                    ),
            )

    /** The Crag strip with no track (sites/crags, Your crags): the athlete's own by visits, nothing picked. */
    val yourCrags: CragField
        get() =
            CragField(
                yours =
                    persistentListOf(
                        CragOption("at://did:plc:importer/app.activitytracker.feed.site/leftflank", "Left Flank", visits = 12),
                        CragOption("at://did:plc:importer/app.activitytracker.feed.site/driveby", "Drive-By Crag", visits = 3),
                        CragOption("at://did:plc:importer/app.activitytracker.feed.site/roadside", "Roadside Crag", visits = 1),
                    ),
            )

    /** The same for an athlete who has never been to a crag: None and the search. */
    val noCrags: CragField
        get() = CragField()

    /** A pool swim's Venue strip with no track: the athlete's pools, the first picked, and the Nearby ask. */
    val poolVenue: VenueField
        get() = EditActivitySamples.venueField.copy(trackStart = null)

    private val climb: ManualActivityState
        get() =
            state(ride, visibility = FormSamples.visibility)
                .copy(
                    type = ActivityTypeField(ActivityType(Sport.CLIMB), typeField.quickTypes),
                    title = textFieldStateOf("Day at Left Flank"),
                    entry = ride.copy(distance = EntryFigureField(), distanceMeters = null, rate = null),
                    crag = yourCrags.copy(chosen = yourCrags.yours.first(), source = CragSource.Pick),
                    ticks = EditActivitySamples.ticksField,
                    venue = VenueField(noun = VenueNoun.ClimbingGyms),
                )

    /**
     * The states beyond these the native form draws: a gravel ride with a description, gear and categories, in imperial, saving, with a
     * description over its limit, and its type sheet.
     */
    val variants: Map<String, ManualActivityState>
        get() {
            val full =
                state(ride, visibility = FormSamples.visibility)
                    .copy(
                        type = ActivityTypeField(ActivityType(Sport.RIDE, SubSport.GRAVEL), typeField.quickTypes),
                        details = manualDetails("Easy spin along the river.", photos = 1),
                        gear = FormSamples.gear,
                    )
            return mapOf(
                "full" to full,
                "imperial" to full.copy(entry = EntrySamples.imperial),
                // The athlete's defaults never read on this device: they choose who sees it before Save works (feed/activity-visibility).
                "mustChoose" to
                    full.copy(visibility = VisibilityFields(activity = Visibility.SELF, mustChoose = true, defaultsUnread = true)),
                // A run logged the day after, with every figure, and the same with a start and a heart rate to check (record/manual-entry).
                "moreFigures" to run(EntrySamples.more),
                "figuresWrong" to run(EntrySamples.wrong),
                "everyFigureWrong" to run(EntrySamples.allWrong),
                "saving" to full.copy(saving = true),
                // A strength session typed set by set (feed/set-editor).
                "strength" to
                    full.copy(type = ActivityTypeField(ActivityType(Sport.STRENGTH), typeField.quickTypes), sets = SetsSamples.three),
                // Yesterday's climb with its crag and routes (sites/crags, climbing/route-ticks), a pool swim, a dive, and long names.
                "climb" to climb,
                "poolSwim" to
                    full.copy(
                        type = ActivityTypeField(ActivityType(Sport.SWIM, SubSport.POOL), typeField.quickTypes),
                        title = textFieldStateOf("Lunch swim"),
                        venue = poolVenue,
                    ),
                "dive" to
                    full.copy(
                        type = ActivityTypeField(ActivityType(Sport.DIVE), typeField.quickTypes),
                        title = textFieldStateOf("Ballroom and back"),
                        details = manualDetails().copy(diveSite = textFieldStateOf("Ginnie Springs")),
                        entry = EntrySamples.dive(),
                    ),
                "longPlaces" to
                    climb.copy(
                        crag =
                            yourCrags.copy(
                                chosen = CragOption("long", "Bathtub Wall and the Upper Tiers of the Undertow, North Fork"),
                                source = CragSource.Pick,
                            ),
                        venue =
                            poolVenue.copy(
                                chosen =
                                    VenueOption("long", "Lexington Community Climbing and Bouldering Centre", persistentListOf("climbing")),
                            ),
                    ),
                "noSubSports" to full.copy(type = ActivityTypeField(ActivityType(Sport.YOGA), typeField.quickTypes)),
                // Past the description's limit: its counter in the error colour, and Save held back.
                "tooLong" to full.copy(details = manualDetails(LONG_DESCRIPTION), textsFit = false),
                // A save the PDS refused for a permission the session lacks: the notice with Sign in again.
                "permissionsSignInAgain" to full.copy(error = UiError(UiError.Kind.PermissionsSignInAgain)),
            )
        }
}

object ImportActivitySamples {
    private fun state(reading: Boolean, preview: ImportPreview?) =
        ImportActivityState(
            reading = reading,
            preview = preview,
            type = typeField,
            title = textFieldStateOf(),
            defaultTitle = preview?.let { DefaultTitle(PartOfDay.Morning, ActivityType(Sport.RIDE)) },
            saving = false,
            error = null,
            eventSink = {},
        )

    private val preview =
        ImportPreview(
            fileName = "morning-ride.fit",
            polyline = Fixed.POLYLINE,
            clock = null,
        )

    private val tarmac = AtUri("at://${Fixed.ALICE.value}/${Nsid.GEAR_ITEM}/3ktarmac")
    private val stumpjumper = AtUri("at://${Fixed.ALICE.value}/${Nsid.GEAR_ITEM}/3kstumpy")

    private val gear =
        GearField(
            options =
                persistentListOf(
                    GearOption(tarmac, "Tarmac", GearType.BIKE, "road", Visibility.PUBLIC),
                    GearOption(stumpjumper, "Stumpjumper", GearType.BIKE, "mountain", Visibility.PUBLIC),
                ),
            selected = persistentListOf(tarmac, stumpjumper),
            conflicts = persistentListOf(GearConflict(GearType.BIKE, persistentListOf("Tarmac", "Stumpjumper"))),
        )

    /** An Edge 840 ride naming three devices not linked yet: the power meter being added, mounted on the Tarmac. */
    private val newDevices =
        NewDevicesFields(
            cards =
                persistentListOf(
                    NewDeviceCard("edge", "Garmin", "Edge 840", recorder = true, serialTail = "2071", type = GearType.DEVICE),
                    NewDeviceCard(
                        "hrm",
                        "Garmin",
                        "HRM 200",
                        recorder = false,
                        sensorKind = SensorType.HEART_RATE,
                        weak = true,
                        decision = NewDeviceDecision.NotGear,
                        type = GearType.SENSOR,
                        kind = "heartRate",
                    ),
                    NewDeviceCard(
                        "meter",
                        "SRAM",
                        "1052",
                        recorder = false,
                        sensorKind = SensorType.POWER,
                        serialTail = "3426",
                        decision = NewDeviceDecision.Add,
                        name = textFieldStateOf("SRAM Power meter"),
                        type = GearType.COMPONENT,
                        kind = "powerMeter",
                        mountOn = tarmac,
                        collections = persistentSetOf("3kcol1"),
                        expanded = true,
                    ),
                ),
            mountOptions = gear.options,
            collections = persistentListOf(GearCollectionOption("3kcol1", "Race kit", 4), GearCollectionOption("3kcol2", "Winter", 2)),
            profileOffer = ProfileLinkOffer("MOUNTAIN", gear.options),
        )

    /** A new, selected row of a run or ride from [file]; samples copy in the rest. */
    private fun row(index: Int, start: String, type: ActivityType, title: String?, file: String) =
        ImportRow(
            index = index,
            title = title,
            defaultTitle = DefaultTitle(PartOfDay.Morning, type),
            type = type,
            start = startAt(start),
            month = LocalDate.parse(start.substringBefore(' ').substringBeforeLast('-') + "-01"),
            elapsed = ROW_ELAPSED,
            distanceMeters = null,
            dive = null,
            device = "Garmin Forerunner 965",
            fileName = file,
            selected = true,
            duplicate = null,
            narrowedTo = null,
        )

    internal val logged =
        DuplicateInfo(
            existing = ExistingActivityPreview("Lunch loop", startAt("2024-05-14 12:01"), "Garmin Fenix 7"),
            inBatchIndex = null,
            hoursApart = 0,
            action = DuplicateAction.Combine,
            actions = persistentListOf(DuplicateAction.Ignore, DuplicateAction.ImportAnyway, DuplicateAction.Combine),
        )

    private val mixedRows =
        persistentListOf(
            row(0, "2024-04-28 07:02", ActivityType(Sport.RUN), "Easy run", "run.fit").copy(distanceMeters = 8_120.0),
            row(1, "2024-05-03 18:15", ActivityType(Sport.RIDE), null, "ride.fit").copy(distanceMeters = 42_300.0),
            row(2, "2024-05-03 18:16", ActivityType(Sport.RIDE), null, "edge.fit")
                // The same upload as ride.fit, found again in another export: an exact copy, left out.
                .copy(
                    distanceMeters = 42_100.0,
                    selected = false,
                    duplicate = logged.copy(existing = null, inBatchIndex = 1, exactCopy = true, action = DuplicateAction.Ignore),
                ),
            row(3, "2024-05-14 12:00", ActivityType(Sport.RUN), "Lunch loop", "lunch.gpx")
                .copy(distanceMeters = 6_400.0, selected = false, duplicate = logged),
            row(4, "2024-05-20 09:30", ActivityType(Sport.DIVE), "Blue Hole", "dives.uddf")
                .copy(dive = DiveRowExtras(31.2, 112), device = "Shearwater Perdix"),
        )

    internal val mixed =
        ImportBatch(
            rows = mixedRows,
            // The dive logbook keeps local time with no zone.
            clocks =
                persistentListOf(
                    FileClock(
                        key = 4,
                        fileName = "dives.uddf",
                        clock =
                            ImportClock(
                                LocalDateTime(2024, 5, 20, 9, 30),
                                TimeZoneOption("America/Denver", "UTC-06:00"),
                                persistentListOf(TimeZoneOption("America/Denver", "UTC-06:00"), TimeZoneOption("UTC", "UTC+00:00")),
                            ),
                    ),
                ),
            originalsBytes = 3_400_000,
        )

    private val strava =
        ImportBatch(
            rows =
                persistentListOf(
                    row(0, "2019-11-02 08:00", ActivityType(Sport.RUN), "Parkrun", "2843.fit.gz").copy(distanceMeters = 5_000.0),
                    row(1, "2019-11-09 08:00", ActivityType(Sport.RUN), "Parkrun PB!", "2911.fit.gz")
                        .copy(distanceMeters = 5_000.0, narrowedTo = Visibility.SELF),
                    row(2, "2020-01-04 10:12", ActivityType(Sport.RIDE), "Zwift: Watopia", "3070.fit.gz").copy(distanceMeters = 30_500.0),
                ),
            skipped = persistentListOf(SkippedFile("4410.tcx.gz", SkipReason.Damaged), SkippedFile("notes.xml", SkipReason.Unsupported)),
            ignoredFiles = 214,
            exports = persistentListOf(BatchExport(ExportKind.Strava, privacy = true)),
            originalsTooLarge = persistentListOf("9001.gpx"),
            originalsBytes = 812_000_000,
        )

    internal fun batchState(batch: ImportBatch) = state(false, null).copy(batch = batch, gear = gear.copy(conflicts = persistentListOf()))

    /**
     * A batch with one activity opened in its sheet. Not in [all]: the screenshot renderer can't draw a modal sheet's window, so UI tests
     * render it instead.
     */
    val batchPreview: ImportActivityState
        get() =
            batchState(
                mixed.copy(
                    preview =
                        ImportItemPreview(
                            index = 2,
                            title = textFieldStateOf(),
                            type = typeField,
                            defaultTitle = DefaultTitle(PartOfDay.Evening, ActivityType(Sport.RIDE)),
                            preview = preview.copy(fileName = "edge.fit"),
                            // The earlier copy it repeats, ride.fit, to compare with.
                            matched =
                                ExistingActivityPreview(
                                    title = null,
                                    start = startAt("2024-05-03 18:15"),
                                    device = "Garmin Forerunner 965",
                                    type = ActivityType(Sport.RIDE),
                                    elapsed = ROW_ELAPSED,
                                    distanceMeters = 42_300.0,
                                ),
                        ),
                ),
            )

    val all: Map<String, ImportActivityState>
        get() =
            mapOf(
                SampleKind.LOADED to state(false, null),
                "reading" to state(true, null),
                "readingProgress" to state(true, null).copy(readProgress = ReadProgress(files = 812, activities = 790)),
                "batch" to batchState(mixed),
                "batchExport" to batchState(strava),
                "batchDuplicates" to batchState(mixed.copy(filter = BatchFilter.Duplicates)),
                // Two taps on the grid: May 1 to 5, the two rides of the 3rd.
                "batchRange" to
                    batchState(
                        mixed.copy(
                            pick = RangePick(range = DateRange(LocalDate(2024, 5, 1), LocalDate(2024, 5, 5))),
                            month = LocalDate(2024, 5, 1),
                        ),
                    ),
                "batchSaving" to batchState(mixed.copy(progress = SaveProgress(queued = 2, total = 4))).copy(saving = true),
                "batchSaved" to state(false, null).copy(batchSaved = BatchSaved(saved = 1_986, skipped = 3)),
                "batchSaveFailed" to
                    batchState(mixed.copy(saveFailure = SaveFailure(UiError(UiError.Kind.SaveActivity), saved = 3, total = 5))),
                "savingImport" to state(false, null).copy(savingImport = SavingImport(SaveProgress(queued = 412, total = 1_362))),
                "stoppedImport" to
                    state(false, null).copy(stoppedImports = persistentListOf(StoppedImport("3kbatch", saved = 120, total = 400))),
                "duplicateCheckFailed" to state(false, preview).copy(duplicateCheck = DuplicateCheck.Failed),
                "preview" to state(false, preview),
                // A file read and its page built: the From card over the shared activity form.
                "previewForm" to read.copy(preview = preview.copy(device = "Garmin Edge 840")),
                "newDevices" to state(false, preview).copy(gear = gear, newDevices = newDevices),
                "afterImport" to
                    state(false, preview)
                        .copy(afterImport = AfterImport(pastImports = PastImportsOffer(persistentListOf("Tarmac"), count = 10))),
            )

    private val details =
        ActivityDetailsFields(textFieldStateOf(), diveSite = null, media = persistentListOf(), maxMedia = 4, eventSink = {})

    /** A single file read, its page built, as the form shows it. */
    internal val read: ImportActivityState
        get() =
            state(false, preview)
                .copy(page = ActivityDetailSamples.ridePage, details = details, gear = gear.copy(conflicts = persistentListOf()))

    internal val lunchLoop = ExistingActivityPreview("Lunch loop", startAt("2024-05-14 12:01"), "Garmin Fenix 7")

    /** Beyond [all]: what the native screen draws and the screenshots don't need again. */
    val variants: Map<String, ImportActivityState>
        get() =
            mapOf(
                "page" to
                    read.copy(
                        originalTooLarge = true,
                        thresholdChanges =
                            persistentListOf(
                                ThresholdChange(Threshold.FUNCTIONAL_THRESHOLD_POWER, from = 231, to = 240),
                                ThresholdChange(Threshold.MAX_HEART_RATE, from = null, to = 188, sport = Sport.RUN),
                            ),
                        gear = gear,
                    ),
                "diveZone" to
                    read.copy(
                        preview =
                            preview.copy(
                                fileName = "blue-hole.xml",
                                polyline = null,
                                clock =
                                    ImportClock(
                                        LocalDateTime(2024, 10, 16, 17, 30),
                                        TimeZoneOption("America/Cancun", "UTC-05:00"),
                                        persistentListOf(
                                            TimeZoneOption("America/Cancun", "UTC-05:00"),
                                            TimeZoneOption("America/New_York", "UTC-04:00"),
                                            TimeZoneOption("Asia/Singapore", "UTC+08:00"),
                                        ),
                                    ),
                            ),
                        type = ActivityTypeField(ActivityType(Sport.DIVE), typeField.quickTypes),
                        defaultTitle = DefaultTitle(PartOfDay.Evening, ActivityType(Sport.DIVE)),
                        page = ActivityDetailSamples.divePage,
                        details = details.copy(diveSite = textFieldStateOf("Blue Hole")),
                    ),
                "duplicate" to read.copy(preview = preview.copy(duplicate = logged)),
                "duplicateUploading" to
                    read.copy(
                        preview = preview.copy(duplicate = logged.copy(stillUploading = true, action = DuplicateAction.ImportAnyway)),
                    ),
                "duplicateChecking" to read.copy(duplicateCheck = DuplicateCheck.Checking),
                "addsRecording" to read.copy(addsRecording = true, addingTo = lunchLoop),
                "tooFar" to read.copy(addsRecording = true, addingTo = lunchLoop, tooFarFromTarget = true),
                "saving" to read.copy(saving = true),
                "saveFailed" to read.copy(error = UiError(UiError.Kind.SaveNewActivity)),
                // A save the PDS refused for a permission the session lacks: the notice with Sign in again.
                "permissionsSignInAgain" to read.copy(error = UiError(UiError.Kind.PermissionsSignInAgain)),
                "loadFailed" to state(false, null).copy(error = UiError(UiError.Kind.ReadActivityFile)),
                // Bringing another app's shared workout in (feed/formy-adoption): read from its file, or only its summary.
                "shared" to
                    read.copy(shared = SharedImport(appName = "Kimbia"), visibility = read.visibility.copy(keptPublicBy = "Kimbia")),
                "sharedSummaryOnly" to
                    read.copy(
                        preview = read.preview?.copy(fileName = ""),
                        shared = SharedImport(appName = "Kimbia", note = SharedImportNote.NoFile),
                    ),
                "sharedReading" to state(false, null).copy(shared = SharedImport(appName = "Kimbia", loading = true)),
                "sharedReadFailed" to state(false, null).copy(shared = SharedImport(), error = UiError(UiError.Kind.ReadSharedActivity)),
                "batchPreview" to batchPreview,
                "batchChecking" to batchState(mixed).copy(duplicateCheck = DuplicateCheck.Failed),
                "savedSuggestions" to
                    state(false, null)
                        .copy(
                            batchSaved = BatchSaved(saved = 12, skipped = 0),
                            savedSuggestions =
                                persistentListOf(
                                    SavedSuggestion(
                                        uri = AtUri("at://${Fixed.ALICE.value}/${Nsid.FEED_ACTIVITY}/3kdive1"),
                                        title = "Blue Hole",
                                        startEpochSeconds = Fixed.NOW.epochSeconds - 7_200,
                                        cue = CombineCue.SameActivity,
                                        other = fakeActivity(),
                                    ),
                                ),
                        ),
                "pastApplying" to
                    state(false, preview)
                        .copy(
                            afterImport =
                                AfterImport(
                                    linksNotSaved = true,
                                    pastImports =
                                        PastImportsOffer(
                                            persistentListOf("Tarmac", "SRAM Power meter"),
                                            count = 10,
                                            applying = true,
                                            done = 4,
                                        ),
                                ),
                        ),
            )
}

private val ROW_ELAPSED = 52.minutes

/** A description five characters past its limit. */
private val LONG_DESCRIPTION = "Easy spin along the river. ".repeat(38).take(1_005)

/** A sample's start, [local] ("2024-05-14 12:01") on a UTC clock. */
internal fun startAt(local: String): ImportStart =
    ImportStart(LocalDateTime.parse(local.replace(' ', 'T')).toInstant(TimeZone.UTC).epochSeconds, utcOffsetMinutes = 0)
