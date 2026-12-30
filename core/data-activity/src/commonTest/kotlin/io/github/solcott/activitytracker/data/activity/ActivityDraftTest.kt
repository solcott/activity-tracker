package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.activityfile.DecodedDive
import io.github.solcott.activitytracker.activityfile.DiveGas
import io.github.solcott.activitytracker.activityfile.DivePosition
import io.github.solcott.activitytracker.activityfile.DiveTank
import io.github.solcott.activitytracker.activityfile.ImportedActivity
import io.github.solcott.activitytracker.activityfile.ImportedDive
import io.github.solcott.activitytracker.activityfile.ImportedMtb
import io.github.solcott.activitytracker.activityfile.ImportedPower
import io.github.solcott.activitytracker.activityfile.ImportedSensor
import io.github.solcott.activitytracker.activityfile.ImportedShifting
import io.github.solcott.activitytracker.activityfile.SensorBattery
import io.github.solcott.activitytracker.activityfile.SensorKind
import io.github.solcott.activitytracker.activityfile.SessionPhysiology
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivitySensor
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DecoModel
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.SensorType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.SwimStroke
import io.github.solcott.activitytracker.lexicon.app.TrainingLoad
import io.github.solcott.activitytracker.lexicon.app.WaterType
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.RecordingResult
import io.github.solcott.activitytracker.location.RecordingState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class ActivityDraftTest {
    private val start = Instant.parse("2026-09-20T07:00:00Z")

    private fun imported(samples: List<LocationSample>) =
        ImportedActivity(
            type = ActivityType(Sport.RUN),
            startedAt = start,
            elapsed = 30.minutes,
            movingSeconds = 1700,
            distanceMeters = 5012.4,
            elevationGainMeters = 41.6,
            maxSpeedMps = 4.25,
            avgHeartRate = 151,
            maxHeartRate = 178,
            avgTemperatureCelsius = 12.34,
            device = "Garmin fenix7",
            samples = samples,
        )

    private fun sample(sec: Long) = LocationSample(47.6 + sec * 1e-4, -122.3, 50.0, null, null, start + sec.seconds)

    @Test
    fun importBecomesARecordInLexiconUnits() {
        val draft =
            ActivityDraft.fromImport(
                imported(listOf(sample(0), sample(30), sample(60))),
                type = ActivityType(Sport.RIDE, SubSport.GRAVEL),
                title = "Imported",
            )
        val record = draft.toRecord(createdAt = start + 1.minutes)

        assertEquals(Sport.RIDE, record.sport, "the athlete's choice wins over the file's")
        assertEquals(SubSport.GRAVEL, record.subSport)
        assertEquals("Imported", record.title)
        assertEquals(start, record.startedAt)
        assertEquals(1800L, record.elapsedTime)
        assertEquals(1700L, record.movingTime)
        assertEquals(5012L, record.distance)
        assertEquals(42L, record.elevationGain)
        assertEquals(2948L, record.avgSpeed) // 5012.4 m / 1700 s = 2.9485 m/s
        assertEquals(4250L, record.maxSpeed)
        assertEquals(151, record.avgHeartRate)
        assertEquals(178, record.maxHeartRate)
        assertEquals(123L, record.avgTemperature)
        assertEquals("Garmin fenix7", record.device)
        assertNull(record.polyline, "the repository adds the trimmed polyline")
        assertEquals(3, draft.route.size)
        assertTrue("<trkpt" in draft.gpx!!.decodeToString())
    }

    @Test
    fun aTitleAndDescriptionFromAFileAreTrimmedAndCutToTheirLimits() {
        val draft =
            ActivityDraft.fromImport(imported(emptyList()), ActivityType(Sport.RUN), title = "  ${"t".repeat(140)}")
                .withDetails(description = FacetedText("n".repeat(1_500)), diveSite = null, photos = emptyList())
        val record = draft.toRecord(start)
        assertEquals("t".repeat(ActivityRecord.MAX_TITLE_GRAPHEMES), record.title)
        assertEquals("n".repeat(ActivityRecord.MAX_DESCRIPTION_GRAPHEMES), record.description)
        assertNull(draft.copy(title = " ", description = "\n").toRecord(start).title, "blank saves none")
    }

    @Test
    fun aPoolSwimsLengthsGoInTheStreamsAndItsPoolLengthOnTheRecord() {
        val streams =
            ActivityStreamData(time = listOf(0, 30), lengths = listOf(Length(0, elapsed = 30, stroke = SwimStroke.FREESTYLE, strokes = 15)))
        val swim = imported(emptyList()).copy(poolLengthCentimeters = 2500, streams = streams)
        val draft = ActivityDraft.fromImport(swim, ActivityType(Sport.SWIM, SubSport.POOL), null)
        assertEquals(streams, draft.streams)
        assertEquals(2500, draft.toRecord(start).poolLength)
        assertNull(ActivityDraft.fromImport(imported(emptyList()), ActivityType(Sport.RUN), null).toRecord(start).poolLength)
    }

    @Test
    fun aTypedSwimKeepsItsPoolAndItsCount() {
        val swim =
            ActivityDraft(
                ActivityType(Sport.SWIM, SubSport.POOL),
                title = null,
                description = null,
                startedAt = start,
                elapsed = 32.minutes,
            )
        fun ActivityDraft.saved() = toRecord(start).let { it.poolLength to it.lengthCount }
        assertEquals(2286 to 64, swim.copy(poolLengthCentimeters = 2286, lengthCount = 64).saved())
        assertEquals(2286 to null, swim.copy(poolLengthCentimeters = 2286).saved())
        assertEquals(null to 64, swim.copy(lengthCount = 64).saved())
        assertEquals(null to null, swim.saved())
        val counted = swim.copy(poolLengthCentimeters = 2286, lengthCount = 64)
        assertEquals(swim.heldCategories(), counted.heldCategories(), "both are as visible as the swim")
        assertFalse(counted == counted.copy(lengthCount = 65))
    }

    @Test
    fun indoorImportHasNoTrack() {
        val draft = ActivityDraft.fromImport(imported(emptyList()), type = ActivityType(Sport.RIDE, SubSport.INDOOR), title = null)
        assertTrue(draft.route.isEmpty())
        assertNull(draft.gpx)
    }

    @Test
    fun sensorsArePublishedWithoutTheirBattery() {
        val ride =
            imported(emptyList())
                .copy(
                    sensors =
                        listOf(
                            ImportedSensor(SensorKind.HeartRate, "Garmin", "HRM 200", SensorBattery.Good, 80),
                            ImportedSensor(SensorKind.Power, "SRAM", null, SensorBattery.Low, null),
                        ),
                )
        val record = ActivityDraft.fromImport(ride, type = ActivityType(Sport.RIDE), title = null).toRecord(createdAt = start)
        assertEquals(
            listOf(
                ActivitySensor(SensorType.HEART_RATE, manufacturer = "Garmin", model = "HRM 200"),
                ActivitySensor(SensorType.POWER, manufacturer = "SRAM", model = null),
            ),
            record.sensors,
        )
        assertNull(ActivityDraft.fromImport(imported(emptyList()), ActivityType(Sport.RUN), null).toRecord(start).sensors)
    }

    @Test
    fun importedDiveBecomesTheRecordsSummaryInLexiconUnits() {
        val dive =
            ImportedDive(
                header =
                    DecodedDive(
                        maxDepthMeters = 30.124,
                        avgDepthMeters = 14.5,
                        diveNumber = 42,
                        surfaceIntervalMinutes = 75,
                        gradientFactorLow = 30,
                        gradientFactorHigh = 70,
                        startCns = 3,
                        endCns = 18,
                        gases = listOf(DiveGas(32, 0), DiveGas(100, 0)),
                        closedCircuit = false,
                        bottomTimeSeconds = 1520.4,
                        sacBarPerMinute = 1.234,
                        rmvLitersPerMinute = 14.8,
                        tanks = listOf(DiveTank(startPressureBar = 210.0, endPressureBar = 62.5, volumeUsedLiters = null)),
                    ),
                minWaterTempCelsius = 7.86,
                profile = emptyList(),
            )
        val record = ActivityDraft.fromImport(imported(emptyList()).copy(dive = dive), ActivityType(Sport.DIVE), null).toRecord(start)
        assertEquals(
            ActivityDive(
                maxDepth = 3012,
                avgDepth = 1450,
                minTemperature = 79,
                bottomTime = 1520,
                surfaceInterval = 4500,
                diveNumber = 42,
                gases = listOf(ActivityDiveGas(32, helium = 0), ActivityDiveGas(100, helium = 0)),
                gradientFactorLow = 30,
                gradientFactorHigh = 70,
                startCns = 3,
                endCns = 18,
                sac = 1234,
                rmv = 14800,
                tanks = listOf(ActivityDiveTank(startPressure = 210_000, endPressure = 62_500)),
            ),
            record.dive,
        )
    }

    private val diveFields =
        ImportedDive(
            header =
                DecodedDive(
                    maxDepthMeters = 25.0,
                    avgDepthMeters = null,
                    diveNumber = null,
                    surfaceIntervalMinutes = null,
                    gradientFactorLow = null,
                    gradientFactorHigh = null,
                    startCns = null,
                    endCns = null,
                    gases = listOf(DiveGas(32, 0)),
                    closedCircuit = false,
                    tanks = listOf(DiveTank(200.0, 60.0, null, volumeLiters = 11.1, gas = DiveGas(32, 0), sensor = "t")),
                    startN2 = 10,
                    endN2 = 55,
                    avgAscentRateMps = 0.15,
                    maxAscentRateMps = 0.3,
                    avgDescentRateMps = 0.2,
                    maxDescentRateMps = 0.4,
                    descentTimeSeconds = 300.4,
                    waterType = WaterType.SALT,
                    waterDensityKgPerM3 = 1025.0,
                    airTemperatureCelsius = -2.5,
                    visibilityMeters = 15.0,
                    altitudeMeters = 450.0,
                    noFlyTimeSeconds = 64_800.0,
                    desaturationTimeSeconds = 72_000.0,
                    highestPpO2Bar = 1.4,
                ),
            minWaterTempCelsius = null,
            profile = emptyList(),
        )

    @Test
    fun aDivesComputerSettingsPublishInMillibar() {
        val settings =
            diveFields.copy(
                header =
                    diveFields.header.copy(
                        decoModel = DecoModel.ZHL16C,
                        ppO2WarnBar = 1.4,
                        ppO2CriticalBar = 1.6,
                        ppO2DecoBar = 1.6,
                        lowSetpointBar = 0.7,
                        highSetpointBar = 1.3,
                        safetyStopSeconds = 180,
                    ),
            )
        val dive =
            ActivityDraft.fromImport(imported(emptyList()).copy(dive = settings), ActivityType(Sport.DIVE), null).toRecord(start).dive!!
        assertEquals(DecoModel.ZHL16C, dive.decoModel)
        assertEquals(listOf(1400, 1600, 1600), listOf(dive.ppO2Warn, dive.ppO2Critical, dive.ppO2Deco))
        assertEquals(700 to 1300, dive.lowSetpoint to dive.highSetpoint)
        assertEquals(180, dive.safetyStopTime)
        val older =
            ActivityDraft.fromImport(imported(emptyList()).copy(dive = diveFields), ActivityType(Sport.DIVE), null).toRecord(start).dive!!
        assertEquals(null, older.decoModel ?: older.ppO2Warn ?: older.lowSetpoint ?: older.safetyStopTime, "none where the file had none")
    }

    @Test
    fun aDivesNewerSummaryAndTanksAreInLexiconUnits() {
        val dive =
            ActivityDraft.fromImport(imported(emptyList()).copy(dive = diveFields), ActivityType(Sport.DIVE), null).toRecord(start).dive!!
        assertEquals(10 to 55, dive.startN2 to dive.endN2)
        assertEquals(
            listOf(150L, 300L, 200L, 400L),
            listOf(dive.avgAscentRate, dive.maxAscentRate, dive.avgDescentRate, dive.maxDescentRate),
        )
        assertEquals(300L, dive.descentTime)
        assertEquals(WaterType.SALT to 1025, dive.waterType to dive.waterDensity)
        assertEquals(-25L, dive.airTemperature)
        assertEquals(1500L, dive.visibility, "centimeters")
        assertEquals(450L, dive.altitude)
        assertEquals(64_800L to 72_000L, dive.noFlyTime to dive.desaturationTime)
        assertEquals(1400, dive.highestPpO2)
        assertEquals(
            listOf(ActivityDiveTank(startPressure = 200_000, endPressure = 60_000, volume = 11_100, gas = ActivityDiveGas(32, helium = 0))),
            dive.tanks,
            "milliliters, and no sensor id",
        )
    }

    @Test
    fun aRidesPowerShiftingAndTrailTotalsArePublishedAndItsTrainingLoadKeptApart() {
        val ride =
            imported(emptyList())
                .copy(
                    type = ActivityType(Sport.RIDE, SubSport.MOUNTAIN),
                    elevationLossMeters = 120.4,
                    avgCadence = 80,
                    maxCadence = 110,
                    power = ImportedPower(180, 650, 210, 300_000.0, 250, 0.84, 45.0),
                    shifting = ImportedShifting(2, 3, emptyList(), emptyList(), emptyList()),
                    mtb = ImportedMtb(jumps = 2, longestHangTimeSeconds = 0.9, longestJumpMeters = 8.2, grit = 12.5, flow = 2.54),
                    calories = 450,
                    aerobicTrainingEffect = 3.4,
                )
        val draft = ActivityDraft.fromImport(ride, ride.type, null)
        val record = draft.toRecord(start)
        assertEquals(120L, record.elevationLoss)
        assertEquals(80 to 110, record.avgCadence to record.maxCadence)
        assertEquals(listOf(180, 650, 210), listOf(record.avgPower, record.maxPower, record.normalizedPower))
        assertEquals(300L, record.work, "kilojoules")
        assertEquals(450, record.calories)
        assertEquals(2 to 3, record.frontShifts to record.rearShifts)
        assertEquals(Triple(2, 125, 25), Triple(record.jumps, record.grit, record.flow), "grit and flow in tenths")
        assertEquals(
            TrainingLoad(ftp = 250, intensityFactor = 84, trainingStressScore = 450, aerobicTrainingEffect = 34),
            draft.trainingLoad,
            "kept for the zones record",
        )
        val json = AtJson.encodeToString(ActivityRecord.serializer(), record)
        assertFalse("ftp" in json || "intensityFactor" in json || "trainingStressScore" in json || "TrainingEffect" in json, json)
    }

    @Test
    fun aRunWithoutPowerHasNoPowerFields() {
        val draft = ActivityDraft.fromImport(imported(emptyList()).copy(avgCadence = 172), ActivityType(Sport.RUN), null)
        val record = draft.toRecord(start)
        assertEquals(172, record.avgCadence)
        assertNull(record.avgPower)
        assertNull(record.normalizedPower)
        assertNull(draft.trainingLoad)
    }

    @Test
    fun hrvGoesWithTheTrainingLoadNeverOnTheRecordOrStreams() {
        val run = imported(emptyList()).copy(hrvRmssd = 42, streams = ActivityStreamData(time = listOf(0, 1), heartRate = listOf(150, 151)))
        val draft = ActivityDraft.fromImport(run, ActivityType(Sport.RUN), null)

        assertEquals(TrainingLoad(hrvRmssd = 42), draft.trainingLoad, "an HRV alone is a load to store")
        val record = AtJson.encodeToString(ActivityRecord.serializer(), draft.toRecord(start))
        assertFalse("hrv" in record.lowercase(), record)
        assertFalse("hrv" in AtJson.encodeToString(ActivityStreamData.serializer(), draft.streams!!).lowercase())
    }

    @Test
    fun garminPhysiologyGoesWithTheTrainingLoadNeverOnTheRecord() {
        val physiology = SessionPhysiology(exerciseLoad = 187, staminaStart = 100, staminaEnd = 70, staminaMin = 48, sweatLossMl = 764)
        val draft = ActivityDraft.fromImport(imported(emptyList()).copy(physiology = physiology), ActivityType(Sport.RIDE), null)

        assertEquals(
            TrainingLoad(exerciseLoad = 187, staminaStart = 100, staminaEnd = 70, staminaMin = 48, sweatLoss = 764),
            draft.trainingLoad,
        )
        val record = AtJson.encodeToString(ActivityRecord.serializer(), draft.toRecord(start)).lowercase()
        assertFalse("stamina" in record || "sweat" in record || "exerciseload" in record, record)
    }

    @Test
    fun countsAndTheUtcOffsetArePublishedOnTheRecord() {
        val row = imported(emptyList()).copy(cycles = 1850, avgStrokeDistanceCentimeters = 1020, utcOffsetMinutes = -300)
        val record = ActivityDraft.fromImport(row, ActivityType(Sport.ROW), null).toRecord(start)

        assertEquals(1850, record.cycles)
        assertEquals(1020, record.avgStrokeDistance)
        assertEquals(-300, record.utcOffset)
        val bare = ActivityDraft.fromImport(imported(emptyList()), ActivityType(Sport.RUN), null).toRecord(start)
        assertNull(bare.cycles)
        assertNull(bare.utcOffset, "a GPX or TCX import has none")
    }

    @Test
    fun aRecordingTakesTheDevicesOffsetAtItsStart() {
        val result = RecordingResult(RecordingState(startedAt = start), endedAt = start + 30.minutes)
        val draft = ActivityDraft.fromRecording(result, ActivityType(Sport.RUN), null, zone = TimeZone.of("Europe/Paris"))

        assertEquals(120, draft.toRecord(start).utcOffset, "Paris in September is on summer time")
    }

    /** record/record-screen-layout, Three laps: the laps marked while recording are the saved activity's. */
    @Test
    fun aRecordingKeepsTheLapsMarked() {
        val samples =
            (0..6).map {
                io.github.solcott.activitytracker.location.LocationSample(0.0, it * 0.001, null, 3.0, 5.0, start + (it * 30).seconds)
            }
        var state = RecordingState.started(null, start)
        samples.forEachIndexed { i, sample ->
            state = state.apply(io.github.solcott.activitytracker.location.RecordingEvent.Sample(sample))
            if (i == 2 || i == 4) state = state.apply(io.github.solcott.activitytracker.location.RecordingEvent.Lap(sample.time))
        }
        val end = start + 3.minutes
        state = state.apply(io.github.solcott.activitytracker.location.RecordingEvent.Paused(end))
        val draft = ActivityDraft.fromRecording(RecordingResult(state, end, samples), ActivityType(Sport.RUN), null)

        val laps = assertNotNull(draft.streams?.laps)
        assertEquals(listOf(0, 60, 120), laps.map { it.start })
        assertEquals(listOf(60, 60, 60), laps.map { it.elapsed })
        assertTrue(kotlin.math.abs(state.distanceMeters - laps.sumOf { it.distance ?: 0 }) <= 2, "the laps add up to the whole")
    }

    /** record/gps-recording, A recording is saved with its heart rate; feed/activity-devices, A recorded activity keeps its sensors. */
    @Test
    fun aRecordingWithAStrapSavesItsHeartRateLikeAnImport() {
        val strap =
            io.github.solcott.activitytracker.location.SensorDevice(
                io.github.solcott.activitytracker.location.SensorKind.HeartRate,
                "AA:BB",
                "Polar H10 A1B2C3",
                "Polar Electro Oy",
                "H10",
                "A1B2C3D4",
                "5.0.0",
                80,
            )
        val samples = (0..120).map { LocationSample(0.0, it * 0.0001, null, 3.0, 5.0, start + it.seconds) }
        val readings =
            (0..120).map {
                io.github.solcott.activitytracker.location.SensorReading(
                    start + it.seconds,
                    io.github.solcott.activitytracker.location.ReadingChannel.HeartRate,
                    if (it < 60) 120 else 160,
                )
            }
        var state = RecordingState.started(null, start)
        samples.zip(readings).forEachIndexed { i, (sample, reading) ->
            state = state.apply(io.github.solcott.activitytracker.location.RecordingEvent.Sample(sample))
            state = state.apply(io.github.solcott.activitytracker.location.RecordingEvent.Reading(reading))
            if (i == 59) state = state.apply(io.github.solcott.activitytracker.location.RecordingEvent.Lap(start + 60.seconds))
        }
        val end = start + 121.seconds
        state = state.apply(io.github.solcott.activitytracker.location.RecordingEvent.Paused(end))
        val draft =
            ActivityDraft.fromRecording(RecordingResult(state, end, samples, readings, listOf(strap)), ActivityType(Sport.RUN), null)

        assertEquals(140, draft.avgHeartRate)
        assertEquals(160, draft.maxHeartRate)
        assertEquals(readings.map { it.value }, draft.streams?.heartRate)
        assertEquals(listOf(120, 160), draft.streams?.laps?.map { it.avgHeartRate })
        assertEquals(listOf(ActivitySensor(SensorType.HEART_RATE, manufacturer = "Polar Electro Oy", model = "H10")), draft.sensors)
        val device = assertNotNull(draft.devices).devices.single()
        assertFalse(device.recorder, "no recorder entry: the phone isn't a device")
        assertEquals(SensorKind.HeartRate, device.kind)
        assertEquals("A1B2C3D4", device.serialNumber)
        assertEquals("bluetoothLowEnergy", device.connection)
        assertEquals("5.0.0", device.softwareVersion)
        assertEquals(80, device.batteryPercent)
        assertTrue("heartRate" in draft.heldCategories(), "Who sees it offers Heart rate")
    }

    @Test
    fun aRecordingWithoutAStrapHasNoHeartRateOrDevices() {
        val samples = (0..10).map { LocationSample(0.0, it * 0.0001, null, 3.0, 5.0, start + it.seconds) }
        val draft =
            ActivityDraft.fromRecording(
                RecordingResult(RecordingState(startedAt = start), start + 10.seconds, samples),
                ActivityType(Sport.RUN),
                null,
            )
        assertNull(draft.avgHeartRate)
        assertNull(draft.streams?.heartRate)
        assertEquals(emptyList(), draft.sensors)
        assertNull(draft.devices)
        assertFalse("heartRate" in draft.heldCategories())
    }

    @Test
    fun aRecordingOfOneLapSavesNoLaps() {
        val result = RecordingResult(RecordingState(startedAt = start), endedAt = start + 30.minutes)
        assertNull(ActivityDraft.fromRecording(result, ActivityType(Sport.RUN), null).streams?.laps)
    }

    @Test
    fun aRecordingNamesTheAppAsItsDevice() {
        val result = RecordingResult(RecordingState(startedAt = start), endedAt = start + 30.minutes)
        val draft = ActivityDraft.fromRecording(result, ActivityType(Sport.RUN), null)

        assertEquals(inAppRecorderName, draft.toRecord(start).device, "null on desktop and web, which can't record")
    }

    @Test
    fun theDescriptionStartsFromTheFilesNotes() {
        val draft = ActivityDraft.fromImport(imported(emptyList()).copy(description = "Turtle at the wall"), ActivityType(Sport.DIVE), null)
        assertEquals("Turtle at the wall", draft.description)
        assertEquals("Mine", draft.withDetails(FacetedText("Mine"), null, emptyList()).description, "the athlete's words replace it")
    }

    @Test
    fun aTracklessDiveKeepsItsSurfaceFixesInItsTrackOnly() {
        val dive = diveFields.copy(header = diveFields.header.copy(entry = DivePosition(13.86, -61.07), exit = DivePosition(13.87, -61.08)))
        val draft = ActivityDraft.fromImport(imported(emptyList()).copy(dive = dive), ActivityType(Sport.DIVE), null)
        val gpx = draft.gpx!!.decodeToString()
        assertTrue("13.86" in gpx && "13.87" in gpx, gpx)
        assertTrue(draft.route.isEmpty(), "no route, so no polyline")
        assertNull(draft.toRecord(start).polyline)

        val logbook = diveFields.copy(header = diveFields.header.copy(entry = DivePosition(17.3157, -87.5346)))
        assertEquals(
            1,
            Regex("<trkpt")
                .findAll(
                    ActivityDraft.fromImport(imported(emptyList()).copy(dive = logbook), ActivityType(Sport.DIVE), null)
                        .gpx!!
                        .decodeToString(),
                )
                .count(),
        )

        val tracked = ActivityDraft.fromImport(imported(listOf(sample(0), sample(30))).copy(dive = dive), ActivityType(Sport.DIVE), null)
        assertEquals(2, tracked.route.size, "a dive with GPS records keeps them")
        assertTrue("13.86" !in tracked.gpx!!.decodeToString())
        assertNull(ActivityDraft.fromImport(imported(emptyList()).copy(dive = diveFields), ActivityType(Sport.DIVE), null).gpx)
    }

    @Test
    fun aWorkoutsRecordCarriesItsPicturesSummaries() {
        val time = (0..1800 step 5).toList()
        val sets =
            (0..<8).flatMap {
                val set = WorkoutSet(it * 200, elapsed = 40, exercise = "squat", reps = 10, weight = 50_000)
                listOf(set, WorkoutSet(it * 200 + 40, elapsed = 60, rest = true))
            }
        val record =
            ActivityDraft(
                    type = ActivityType(Sport.STRENGTH),
                    title = null,
                    description = null,
                    startedAt = start,
                    elapsed = 30.minutes,
                    streams = ActivityStreamData(time = time, heartRate = time.map { 130 }, sets = sets),
                )
                .toRecord(start)
        assertEquals(8, record.setPreview?.size)
        assertEquals(8, record.setCount)
        assertEquals(4_000_000, record.setVolume)
        assertEquals(List(60) { 130 }, record.heartRateProfile)
        assertNull(record.powerProfile)
        assertNull(record.lengthTimes)
    }

    /** A dive typed by hand (feed/dive-editor). */
    private fun typed(dive: ActivityDive?) =
        ActivityDraft(ActivityType(Sport.DIVE), title = null, description = null, startedAt = start, elapsed = 48.minutes, dive = dive)

    @Test
    fun aTypedDiveKeepsItsFiguresBesideItsSite() {
        val figures = ActivityDive(maxDepth = 3020, visibility = 0, tanks = listOf(ActivityDiveTank(gas = ActivityDiveGas(32, helium = 0))))
        val draft = typed(figures).withDetails(description = null, diveSite = " Blue Hole ", photos = emptyList())
        assertEquals(figures.copy(site = "Blue Hole"), draft.toRecord(start).dive)
        assertFalse(DetailCategory.DIVE in draft.heldCategories(), "a typed summary is as visible as the dive")
        assertEquals(ActivityDive(site = "Blue Hole"), typed(null).withDetails(null, "Blue Hole", emptyList()).toRecord(start).dive)
        assertNull(typed(null).withDetails(null, " ", emptyList()).toRecord(start).dive, "nothing typed stores nothing")
    }
}
