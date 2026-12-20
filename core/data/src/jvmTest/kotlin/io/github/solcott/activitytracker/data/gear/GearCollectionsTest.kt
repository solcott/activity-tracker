package io.github.solcott.activitytracker.data.gear

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The athlete's gear collections (`gear/gear-collections`): `gear.collection` records in `self` only. */
class GearCollectionsTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val created = Instant.parse("2026-10-23T12:00:00Z")
    private val tarmac = GearItem("3tarmac", GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created), Visibility.PUBLIC)
    private val aeroHelmet =
        GearItem("3helmet", GearItemRecord("Aero helmet", type = GearType.HELMET, createdAt = created), Visibility.PUBLIC)
    private val raceShoes = GearItem("3shoes", GearItemRecord("Race shoes", type = GearType.SHOES, createdAt = created), Visibility.SELF)
    private val powerMeter =
        GearItem("3power", GearItemRecord("Power meter", type = GearType.COMPONENT, createdAt = created), Visibility.SELF)
    private val items = listOf(tarmac, aeroHelmet, raceShoes, powerMeter)
    private val raceKit = GearCollectionRecord("Race kit", createdAt = created, items = items.map { it.uri(did) })

    /** The session the last [collections] came from, whose queued changes the next one (or [sent]) sends first. */
    private var last: FakeAthletePds.Session? = null

    private suspend fun collections(scope: String? = null): GearCollections {
        last?.outbox?.drain()
        return pds.session(scope).also { last = it }.gearCollections
    }

    /** Sends the changes queued so far, and checks they all went. */
    private suspend fun sent() = assertEquals(0, checkNotNull(last).outbox.drain(), "every queued change is sent")

    @Test
    fun raceKitListsItsItemsInOrderAndIsStoredInSelfOnly() = runTest {
        val repo = collections()
        val saved = repo.save(null, raceKit)
        sent()

        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.GEAR_COLLECTION, saved.rkey), "nothing about it is in the repo")
        val read = collections().all(items).single()
        assertEquals("Race kit", read.record.name)
        assertEquals(items.map { it.uri(did) }, read.items)
    }

    @Test
    fun anEditKeepsFieldsAnotherVersionWrote() = runTest {
        // data/outbox: the form builds the collection whole; the stored one's unknown fields stay.
        val saved = collections().save(null, raceKit)
        sent()
        val key = "${Nsid.GEAR_COLLECTION}/${saved.rkey}"
        val self = pds.stored.getValue(Visibility.SELF)
        self[key] = JsonObject(self.getValue(key) + ("future" to JsonPrimitive("kept")))

        val repo = collections()
        repo.save(repo.all(items).single(), raceKit.copy(name = "Kit"))
        sent()

        assertEquals(JsonPrimitive("kept"), self.getValue(key)["future"])
        assertEquals(JsonPrimitive("Kit"), self.getValue(key)["name"])
    }

    @Test
    fun anItemCanBeInTwoCollections() = runTest {
        val repo = collections()
        val kit = repo.save(null, raceKit)
        val winter = repo.save(null, GearCollectionRecord("Winter training", createdAt = created))

        repo.setMembership(powerMeter.uri(did), setOf(kit.rkey, winter.rkey))

        val all = repo.all(items).associateBy { it.record.name }
        assertTrue(powerMeter.uri(did) in all.getValue("Race kit").items)
        assertEquals(listOf(powerMeter.uri(did)), all.getValue("Winter training").items)
        assertEquals(setOf(kit.rkey, winter.rkey), repo.collectionsOf(powerMeter.uri(did)))
    }

    @Test
    fun joiningAddsAtTheEndAndLeavingRemoves() = runTest {
        val repo = collections()
        val kit = repo.save(null, raceKit.copy(items = listOf(tarmac.uri(did))))

        repo.setMembership(aeroHelmet.uri(did), setOf(kit.rkey))
        assertEquals(listOf(tarmac.uri(did), aeroHelmet.uri(did)), repo.all(items).single().items)

        repo.setMembership(aeroHelmet.uri(did), emptySet())
        assertEquals(listOf(tarmac.uri(did)), repo.all(items).single().items)
    }

    @Test
    fun aDeletedMemberIsHidden() = runTest {
        val repo = collections()
        repo.save(null, raceKit)

        val read = repo.all(items - raceShoes).single()

        assertEquals(listOf(tarmac, aeroHelmet, powerMeter).map { it.uri(did) }, read.items)
    }

    @Test
    fun deletingACollectionRemovesOnlyIt() = runTest {
        val repo = collections()
        val kit = repo.save(null, raceKit)

        repo.delete(kit.rkey)

        assertEquals(emptySet(), pds.placesOf(Nsid.GEAR_COLLECTION, kit.rkey))
        assertTrue(repo.all(items).isEmpty())
    }

    @Test
    fun anOlderSessionIsAskedToSignInAgain() = runTest {
        val repo = collections(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}")

        assertFalse(repo.canSave)
        assertFailsWith<GearNeedsSignInException> { repo.save(null, raceKit) }
        assertTrue(pds.writes.isEmpty())
    }

    @Test
    fun aMembershipChangeMadeOfflineShowsAtOnceAndKeepsAnotherDevicesMember() = runTest {
        val kit = collections().save(null, GearCollectionRecord("Race kit", createdAt = created, items = listOf(tarmac.uri(did))))
        sent()
        val phone = pds.session()
        val laptop = pds.session()
        phone.gearCollections.all(items)
        pds.pdsUnreachable = true
        phone.gearCollections.setMembership(raceShoes.uri(did), setOf(kit.rkey))
        assertEquals(listOf(tarmac.uri(did), raceShoes.uri(did)), phone.gearCollections.all(items).single().items, "shown at once")
        assertEquals(1, phone.outbox.drain(), "queued until the PDS answers")

        pds.pdsUnreachable = false
        laptop.gearCollections.setMembership(aeroHelmet.uri(did), setOf(kit.rkey))
        assertEquals(0, laptop.outbox.drain())
        assertEquals(0, phone.outbox.drain())

        assertEquals(
            listOf(tarmac.uri(did), aeroHelmet.uri(did), raceShoes.uri(did)),
            collections().all(items).single().items,
            "the laptop's helmet is kept",
        )
    }

    @Test
    fun joiningACollectionWhoseSaveWasRefusedWaitsBesideItAndIsNotLost() = runTest {
        val session = pds.session()
        val repo = session.gearCollections
        pds.failPutsOf = Nsid.GEAR_COLLECTION
        val kit = repo.save(null, GearCollectionRecord("Race kit", createdAt = created))
        repo.setMembership(raceShoes.uri(did), setOf(kit.rkey))
        session.outbox.drain()
        assertEquals(2, session.rejected.changes.first().size, "the join is refused with the save it needs, not sent and dropped")

        pds.failPutsOf = null
        for (change in session.rejected.changes.first()) session.rejected.retry(change)

        assertEquals(listOf(raceShoes.uri(did)), pds.session().gearCollections.all(items).single().items)
    }
}
