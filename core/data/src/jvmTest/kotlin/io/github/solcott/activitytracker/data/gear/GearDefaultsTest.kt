package io.github.solcott.activitytracker.data.gear

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearProfileLink
import io.github.solcott.activitytracker.lexicon.app.GearSensorLink
import io.github.solcott.activitytracker.lexicon.app.GearSportDefault
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.SensorKey
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Defaults per activity type (`gear/activity-gear`): the `gear.autoAssign` record in `self`, and how a type resolves. */
class GearDefaultsTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val created = Instant.parse("2026-10-20T12:00:00Z")
    private val tarmac = GearItem("3tarmac", GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created), Visibility.PUBLIC)
    private val stumpjumper =
        GearItem("3stumpy", GearItemRecord("Stumpjumper", type = GearType.BIKE, createdAt = created), Visibility.PUBLIC)
    private val helmet = GearItem("3helmet", GearItemRecord("Helmet", type = GearType.HELMET, createdAt = created), Visibility.SELF)
    private val items = listOf(tarmac, stumpjumper, helmet)

    private fun uri(item: GearItem): AtUri = item.uri(did)

    private val ride = ActivityType(Sport.RIDE)
    private val mountain = ActivityType(Sport.RIDE, SubSport.MOUNTAIN)

    private val rules =
        GearAutoAssignRecord(
            updatedAt = created,
            sports =
                listOf(
                    GearSportDefault(Sport.RIDE, gear = listOf(uri(tarmac), uri(helmet))),
                    GearSportDefault(Sport.RIDE, gear = listOf(uri(stumpjumper)), subSport = SubSport.MOUNTAIN),
                ),
        )

    /** The session the last [defaults] came from, whose queued changes the next one (or [sent]) sends first. */
    private var last: FakeAthletePds.Session? = null

    private suspend fun defaults(scope: String? = null): GearDefaults {
        last?.outbox?.drain()
        return pds.session(scope).also { last = it }.gearDefaults
    }

    /** Sends the changes queued so far, and checks they all went. */
    private suspend fun sent() = assertEquals(0, checkNotNull(last).outbox.drain(), "every queued change is sent")

    @Test
    fun aSportDefaultStartsTheSport() {
        assertEquals(listOf(uri(tarmac), uri(helmet)), GearDefaults.forType(rules, ride, items, did))
    }

    @Test
    fun aSubSportDefaultReplacesTheSportsOfTheSameGearTypeOnly() {
        assertEquals(listOf(uri(stumpjumper), uri(helmet)), GearDefaults.forType(rules, mountain, items, did))
        // Gravel has no entry of its own: the ride defaults.
        assertEquals(listOf(uri(tarmac), uri(helmet)), GearDefaults.forType(rules, ActivityType(Sport.RIDE, SubSport.GRAVEL), items, did))
    }

    @Test
    fun retiredAndDeletedItemsAreNoDefaults() {
        val retired = tarmac.copy(record = tarmac.record.copy(retiredAt = created))
        assertEquals(listOf(uri(helmet)), GearDefaults.forType(rules, ride, listOf(retired, stumpjumper, helmet), did))
        assertEquals(listOf(uri(tarmac)), GearDefaults.forType(rules, ride, listOf(tarmac), did), "the helmet was deleted")
        assertEquals(emptyList(), GearDefaults.forType(rules, ActivityType(Sport.RUN), items, did))
    }

    @Test
    fun settingTypesWritesTheRecordInSelfOnly() = runTest {
        val repo = defaults()
        repo.setTypes(uri(tarmac), listOf(ride))
        repo.setTypes(uri(stumpjumper), listOf(mountain))
        repo.setTypes(uri(helmet), listOf(ride))
        sent()

        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.RKEY))
        val stored =
            AtJson.decodeFromJsonElement(
                GearAutoAssignRecord.serializer(),
                pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GEAR_AUTO_ASSIGN}/self"),
            )
        assertEquals(rules.sports, stored.sports)
        assertEquals(listOf(uri(stumpjumper), uri(helmet)), defaults().forType(mountain, items), "another device reads the same")
        assertEquals(listOf(mountain), GearDefaults.typesFor(repo.load(), uri(stumpjumper)))
    }

    @Test
    fun clearingAnItemsTypesDropsEmptyEntries() = runTest {
        val repo = defaults()
        repo.setTypes(uri(stumpjumper), listOf(mountain))
        val after = repo.setTypes(uri(stumpjumper), emptyList())
        assertEquals(null, after.sports)
    }

    @Test
    fun anOlderSessionIsAskedToSignInAgain() = runTest {
        val repo = defaults(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}")
        val e = assertFailsWith<XrpcException> { repo.setTypes(uri(tarmac), listOf(ride)) }
        assertEquals(SpaceErrors.SCOPE_MISSING, e.error)
        assertEquals(emptySet(), pds.placesOf(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.RKEY))
    }

    private val meter = SensorKey(manufacturer = "SRAM", serialNumber = "3236233426")
    private val edge = SensorKey(manufacturer = "Garmin", serialNumber = "3510682071")

    @Test
    fun linkingADeviceRemovesItsIgnore() = runTest {
        val repo = defaults()
        repo.editLinks(GearLinkEdit(ignore = listOf(edge)))
        val after =
            repo.editLinks(
                GearLinkEdit(
                    link = listOf(GearSensorLink(SensorKey(manufacturer = "garmin", serialNumber = "3510682071"), gear = uri(tarmac))),
                ),
            )
        assertEquals(null, after.ignored)
        assertEquals(listOf(uri(tarmac)), after.sensors?.map { it.gear })
        assertEquals(after.sensors, defaults().load().sensors, "stored in self")
        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.RKEY))
    }

    @Test
    fun ignoringADeviceRemovesItsLink() = runTest {
        val repo = defaults()
        repo.editLinks(GearLinkEdit(link = listOf(GearSensorLink(meter, gear = uri(tarmac)))))
        val after = repo.editLinks(GearLinkEdit(ignore = listOf(meter)))
        assertEquals(null, after.sensors)
        assertEquals(listOf(meter), after.ignored)
    }

    @Test
    fun aKeyLinksToOneItemAndUnlinkingLeavesTheRest() = runTest {
        val repo = defaults()
        repo.setTypes(uri(tarmac), listOf(ride))
        repo.editLinks(GearLinkEdit(link = listOf(GearSensorLink(meter, gear = uri(tarmac)), GearSensorLink(edge, gear = uri(tarmac)))))
        val relinked = repo.editLinks(GearLinkEdit(link = listOf(GearSensorLink(meter, gear = uri(stumpjumper)))))
        assertEquals(listOf(edge to uri(tarmac), meter to uri(stumpjumper)), relinked.sensors?.map { it.key to it.gear })
        val after = repo.editLinks(GearLinkEdit(unlink = listOf(meter)))
        assertEquals(listOf(edge), after.sensors?.map { it.key })
        assertEquals(listOf(uri(tarmac)), after.sports?.single()?.gear, "defaults are kept")
    }

    @Test
    fun aProfileLinksToOneItem() = runTest {
        val repo = defaults()
        repo.editLinks(GearLinkEdit(linkProfiles = listOf(GearProfileLink("MOUNTAIN", gear = uri(tarmac)))))
        val after = repo.editLinks(GearLinkEdit(linkProfiles = listOf(GearProfileLink("MOUNTAIN", gear = uri(stumpjumper)))))
        assertEquals(listOf(GearProfileLink("MOUNTAIN", gear = uri(stumpjumper))), after.profiles)
        assertEquals(null, repo.editLinks(GearLinkEdit(unlinkProfiles = setOf("MOUNTAIN"))).profiles)
    }

    @Test
    fun anOlderSessionCantLink() = runTest {
        val repo = defaults(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}")
        val e = assertFailsWith<XrpcException> { repo.editLinks(GearLinkEdit(ignore = listOf(edge))) }
        assertEquals(SpaceErrors.SCOPE_MISSING, e.error)
    }

    @Test
    fun aChangeToARecordNeverReadIsQueuedAndKeepsWhatIsStored() = runTest {
        val setUp = pds.session()
        setUp.gearDefaults.setTypes(uri(tarmac), listOf(ride))
        setUp.gearDefaults.editLinks(GearLinkEdit(link = listOf(GearSensorLink(meter, gear = uri(tarmac)))))
        assertEquals(0, setUp.outbox.drain())

        // A session that has read nothing and can't now: an unlink looks like no change to what it has, and is kept all the same.
        val phone = pds.session()
        pds.pdsUnreachable = true
        phone.gearDefaults.editLinks(GearLinkEdit(unlink = listOf(meter)))
        assertEquals(null, phone.gearDefaults.current.value, "nothing unread is shown as the record")
        assertEquals(1, phone.outbox.drain(), "queued until the PDS answers")
        pds.pdsUnreachable = false
        assertEquals(0, phone.outbox.drain())

        val stored = defaults().load()
        assertEquals(null, stored.sensors)
        assertEquals(listOf(uri(tarmac)), stored.sports?.single()?.gear, "the default it never read is kept")
    }

    @Test
    fun aChangeMadeOfflineShowsAtOnceAndKeepsAnotherDevicesChangeWhenSent() = runTest {
        val phone = pds.session()
        val laptop = pds.session()
        pds.pdsUnreachable = true
        phone.gearDefaults.setTypes(uri(tarmac), listOf(ride))
        assertEquals(listOf(ride), GearDefaults.typesFor(phone.gearDefaults.load(), uri(tarmac)), "shown at once")
        assertEquals(1, phone.outbox.drain(), "queued until the PDS answers")

        // Meanwhile the laptop makes the Stumpjumper the mountain bike default, and that's sent first.
        pds.pdsUnreachable = false
        laptop.gearDefaults.setTypes(uri(stumpjumper), listOf(mountain))
        assertEquals(0, laptop.outbox.drain())

        assertEquals(0, phone.outbox.drain())
        val stored =
            AtJson.decodeFromJsonElement(
                GearAutoAssignRecord.serializer(),
                pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GEAR_AUTO_ASSIGN}/self"),
            )
        assertEquals(
            setOf(
                GearSportDefault(Sport.RIDE, gear = listOf(uri(tarmac))),
                GearSportDefault(Sport.RIDE, gear = listOf(uri(stumpjumper)), subSport = SubSport.MOUNTAIN),
            ),
            stored.sports.orEmpty().toSet(),
            "both devices' defaults are kept",
        )
    }
}
