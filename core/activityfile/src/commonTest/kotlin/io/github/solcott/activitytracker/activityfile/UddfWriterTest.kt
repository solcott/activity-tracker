package io.github.solcott.activitytracker.activityfile

import io.github.solcott.activitytracker.activityfile.UddfExportFixtures.decoDive
import io.github.solcott.activitytracker.activityfile.UddfExportFixtures.olderDive
import io.github.solcott.activitytracker.activityfile.UddfExportFixtures.start
import io.github.solcott.activitytracker.activityfile.UddfExportFixtures.streams
import io.github.solcott.activitytracker.activityfile.UddfExportFixtures.typedDive
import io.github.solcott.activitytracker.activityfile.UddfExportFixtures.write
import io.github.solcott.activitytracker.activityfile.UddfExportFixtures.zone
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.DiveAlert
import io.github.solcott.activitytracker.lexicon.app.DiveAlertKind
import io.github.solcott.activitytracker.lexicon.app.GasSwitch
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest

class UddfWriterTest {
    private val reader = ActivityFileReader { error("not FIT") }

    private suspend fun readBack(activity: ExportActivity) = reader.read(write(activity).encodeToByteArray()).single().inZone(zone)

    private fun switchmixes(xml: String) =
        Regex("""<divetime>(\d+)</divetime>(?:<heartrate>\d+</heartrate>)?<switchmix ref="([^"]+)"/>""")
            .findAll(xml)
            .map { it.groupValues[1].toInt() to it.groupValues[2] }
            .toList()

    @Test
    fun aDecoDiveImportsBackAsTheSameDive() = runTest {
        val read = readBack(decoDive)
        assertEquals(Sport.DIVE, read.type.sport)
        assertEquals(start, read.startedAt)
        assertEquals(2880.seconds, read.elapsed)
        assertEquals("Shearwater Perdix 2", read.device)
        val dive = read.dive!!
        assertEquals(31.2, dive.header.maxDepthMeters)
        assertEquals(22.1, dive.header.avgDepthMeters)
        assertEquals(212, dive.header.diveNumber)
        assertEquals(90, dive.header.surfaceIntervalMinutes)
        assertEquals("Blue Hole", dive.header.siteName)
        assertEquals(DivePosition(17.3155, -87.5347), dive.header.entry)
        assertEquals(listOf(DiveGas(21, 0), DiveGas(50, 0)), dive.header.gases)
        assertEquals(29.1, dive.header.airTemperatureCelsius!!, 1e-9)
        assertEquals(25.0, dive.header.visibilityMeters)
        assertEquals(0.0, dive.header.altitudeMeters)
        assertEquals(72_000.0, dive.header.noFlyTimeSeconds)
        assertEquals(50_400.0, dive.header.desaturationTimeSeconds)
        assertEquals(1.61, dive.header.highestPpO2Bar)
        assertEquals(
            listOf(
                DiveTank(200.0, 84.8, null, volumeLiters = 11.1, gas = DiveGas(21, 0), sensor = "tank0"),
                DiveTank(210.0, 162.0, null, volumeLiters = 5.7, gas = DiveGas(50, 0), sensor = "tank1"),
            ),
            dive.header.tanks.map { it.copy(volumeLiters = it.volumeLiters?.let { v -> kotlin.math.round(v * 10) / 10 }) },
        )
        val back = read.streams!!
        assertEquals(streams.time, back.time)
        assertEquals(streams.depth, back.depth)
        assertEquals(streams.temperature, back.temperature)
        assertEquals(streams.heartRate, back.heartRate)
        assertEquals(streams.ppO2, back.ppO2)
        assertEquals(streams.cns, back.cns)
        assertEquals(streams.ndl, back.ndl)
        assertEquals(streams.decoStopDepth, back.decoStopDepth)
        assertEquals(streams.decoStopTime, back.decoStopTime)
        assertEquals(streams.gasSwitches, back.gasSwitches)
        assertEquals(streams.tankPressures, back.tankPressures)
    }

    @Test
    fun alertsUddfNamesComeBackAtTheirWaypoints() = runTest {
        val xml = write(decoDive)
        assertTrue("<waypoint><alarm>ascent</alarm>" in xml, "alarm leads its waypoint")
        assertFalse("battery" in xml, "FIT-only alerts aren't written")
        assertEquals(
            listOf(
                DiveAlert(600, kind = DiveAlertKind.MICROBUBBLES),
                DiveAlert(2400, kind = DiveAlertKind.ASCENT_CRITICAL),
                DiveAlert(2460, kind = DiveAlertKind.NEAR_SURFACE),
            ),
            readBack(decoDive).streams?.diveAlerts,
            "each on the first waypoint at or after it",
        )
        assertNull(readBack(olderDive).streams?.diveAlerts)
    }

    @Test
    fun theFileHoldsOneDiveInSiUnits() {
        val xml = write(decoDive)
        assertEquals(1, Regex("<repetitiongroup ").findAll(xml).count())
        assertEquals(1, Regex("<dive ").findAll(xml).count())
        assertTrue("<greatestdepth>31.2</greatestdepth>" in xml)
        assertTrue("<diveduration>2880</diveduration>" in xml)
        assertTrue("<divenumber>212</divenumber>" in xml)
        assertTrue("<passedtime>5400</passedtime>" in xml)
        assertTrue("""<mix id="mix-21-0"><name>Air</name><o2>0.21</o2><he>0</he></mix>""" in xml)
        assertTrue("""<mix id="mix-50-0"><name>EAN50</name><o2>0.5</o2><he>0</he></mix>""" in xml)
        assertTrue("<temperature>285.65</temperature>" in xml, "Kelvin")
        assertTrue("<calculatedpo2>86000</calculatedpo2>" in xml, "Pascal")
        assertTrue("""<tankpressure ref="tank0">20000000</tankpressure>""" in xml)
        assertTrue("""<decostop kind="mandatory" decodepth="6" duration="180"/>""" in xml)
        assertEquals(listOf(0 to "mix-21-0", 1920 to "mix-50-0"), switchmixes(xml))
        assertTrue("""<divecomputer id="dc"><name>Shearwater Perdix 2</name><model>Shearwater Perdix 2</model></divecomputer>""" in xml)
    }

    @Test
    fun aFirstDiveOfTheDayHasNoSurfaceInterval() {
        val xml = write(decoDive.copy(dive = decoDive.dive!!.copy(surfaceInterval = null)))
        assertFalse("surfaceintervalbeforedive" in xml)
    }

    @Test
    fun localTimeIsWrittenInTheGivenZoneWithNoOffset() {
        assertTrue("<datetime>2026-09-20T09:10:00</datetime>" in write(decoDive))
    }

    @Test
    fun anOlderDiveSwitchesOnlyToItsFirstGasAtTheStart() = runTest {
        val xml = write(olderDive)
        assertTrue("""<mix id="mix-50-0">""" in xml, "both gases defined")
        assertEquals(listOf(0 to "mix-21-0"), switchmixes(xml))
        val read = readBack(olderDive)
        assertEquals(start, read.startedAt)
        assertEquals(streams.depth, read.streams!!.depth)
        assertEquals(31.2, read.dive!!.header.maxDepthMeters)
        assertEquals(DiveGas(21, 0), read.dive.header.gases.first())
        assertEquals(listOf(GasSwitch(0, oxygen = 21, helium = 0)), read.streams.gasSwitches)
    }

    @Test
    fun eachGasNoStoredTankHoldsGetsAGasOnlyTank() = runTest {
        val noTanks =
            decoDive.copy(
                dive = decoDive.dive!!.copy(tanks = null),
                points = decoDive.points.map { it.copy(tankPressuresBar = emptyList()) },
            )
        val xml = write(noTanks)
        assertTrue("""<tankdata id="tank0"><link ref="mix-21-0"/></tankdata>""" in xml)
        assertTrue("""<tankdata id="tank1"><link ref="mix-50-0"/></tankdata>""" in xml)
        val read = readBack(noTanks)
        assertEquals(emptyList(), read.dive!!.header.tanks, "a gas-only tank isn't imported as a tank")
        assertEquals(listOf(DiveGas(21, 0), DiveGas(50, 0)), read.dive.header.gases)
        assertEquals(streams.gasSwitches, read.streams!!.gasSwitches)

        val oneTank = decoDive.copy(dive = decoDive.dive.copy(tanks = decoDive.dive.tanks!!.take(1)))
        assertEquals(
            listOf("tank0", "tank1"),
            Regex("""<tankdata id="([^"]+)"""").findAll(write(oneTank)).map { it.groupValues[1] }.toList(),
            "the stored tank holds air, so only 50% gets a gas-only tank, numbered after it",
        )
        assertTrue("""<tankdata id="tank1"><link ref="mix-50-0"/></tankdata>""" in write(oneTank))
        assertEquals(2, Regex("<tankdata ").findAll(write(decoDive)).count(), "both gases are in stored tanks")
    }

    @Test
    fun aMergedDiveDefinesAGasOnlyItsSwitchesName() = runTest {
        val merged =
            decoDive.copy(
                dive = decoDive.dive!!.copy(gases = listOf(ActivityDiveGas(21, helium = 0)), tanks = null),
                gasSwitches = listOf(GasSwitch(0, oxygen = 21, helium = 0), GasSwitch(1920, oxygen = 32, helium = 0)),
                points = decoDive.points.map { it.copy(tankPressuresBar = emptyList()) },
            )
        val xml = write(merged)
        assertTrue("""<mix id="mix-32-0"><name>EAN32</name><o2>0.32</o2><he>0</he></mix>""" in xml)
        assertEquals(listOf(0 to "mix-21-0", 1920 to "mix-32-0"), switchmixes(xml))
        assertEquals(
            listOf(GasSwitch(0, oxygen = 21, helium = 0), GasSwitch(1920, oxygen = 32, helium = 0)),
            readBack(merged).streams!!.gasSwitches,
        )
    }

    @Test
    fun aClosedCircuitDiveSaysSo() = runTest {
        val ccr = decoDive.copy(dive = decoDive.dive!!.copy(closedCircuit = true))
        val xml = write(ccr)
        assertEquals(1, Regex("""<divemode type="closedcircuit"/>""").findAll(xml).count())
        assertTrue(readBack(ccr).dive!!.header.closedCircuit)
        assertFalse("divemode" in write(decoDive))
    }

    @Test
    fun aDiveWithNoSiteAndNoTrackHasNoDiveSite() = runTest {
        val xml = write(olderDive)
        assertFalse("divesite" in xml)
        assertFalse("""<link ref="site"/>""" in xml)
        assertNull(readBack(olderDive).dive!!.header.siteName)
    }

    @Test
    fun pointsWithoutDepthAndRepeatsInASecondAddNoWaypoints() {
        val first = decoDive.points.first()
        val extra =
            listOf(
                first.copy(time = start + 500.milliseconds - 1.milliseconds, latitude = 17.0, longitude = -87.0, depthMeters = 9.9),
                ExportPoint(time = start + 30.seconds, latitude = 17.0, longitude = -87.0),
            )
        val activity = decoDive.copy(points = (decoDive.points + extra).sortedBy { it.time })
        val xml = write(activity)
        assertEquals(streams.time.size, Regex("<waypoint>").findAll(xml).count())
        assertFalse("<depth>9.9</depth>" in xml, "the first point of the second is kept")
        assertFalse("<divetime>30</divetime>" in xml)
    }

    @Test
    fun specialCharactersInTheSiteAndDeviceAreEscaped() = runTest {
        val activity = decoDive.copy(dive = decoDive.dive!!.copy(site = "Dan's <Reef> & \"Wall\""), device = "A&B <DC>")
        val xml = write(activity)
        assertTrue("<name>Dan's &lt;Reef&gt; &amp; \"Wall\"</name>" in xml)
        assertTrue("<model>A&amp;B &lt;DC&gt;</model>" in xml)
        val read = readBack(activity)
        assertEquals("Dan's <Reef> & \"Wall\"", read.dive!!.header.siteName)
        assertEquals("A&B <DC>", read.device)
    }

    @Test
    fun aTypedDiveHasNoSamplesAndComesBackTheSame() = runTest {
        assertFalse("<samples" in write(typedDive) || "<waypoint" in write(typedDive), "no profile is made up")
        val read = readBack(typedDive)
        assertEquals(start, read.startedAt)
        assertEquals(2880.seconds, read.elapsed)
        assertNull(read.streams?.depth)
        val dive = read.dive!!
        assertEquals(emptyList(), dive.profile)
        assertEquals(24.0, dive.minWaterTempCelsius!!, 1e-9)
        assertEquals(30.2, dive.header.maxDepthMeters)
        assertEquals(18.3, dive.header.avgDepthMeters)
        assertEquals(25.0, dive.header.visibilityMeters)
        assertEquals(212, dive.header.diveNumber)
        assertEquals("Blue Hole", dive.header.siteName)
        assertEquals(listOf(DiveGas(21, 0), DiveGas(50, 0)), dive.header.gases)
        assertEquals(listOf(200.0 to 60.0, 200.0 to 150.0), dive.header.tanks.map { it.startPressureBar to it.endPressureBar })
        assertEquals(listOf(11.1, 5.7), dive.header.tanks.map { kotlin.math.round(it.volumeLiters!! * 10) / 10 })
        assertEquals(listOf(DiveGas(21, 0), DiveGas(50, 0)), dive.header.tanks.map { it.gas })
    }

    /** The schema requires a greatest depth, so the file says 0, which isn't a depth to import. */
    @Test
    fun aTypedDiveWithNoDepthComesBackWithNone() = runTest {
        val read = readBack(typedDive.copy(dive = ActivityDive(visibility = 2500)))
        assertNull(read.dive!!.header.maxDepthMeters)
        assertEquals(25.0, read.dive.header.visibilityMeters)
    }
}
