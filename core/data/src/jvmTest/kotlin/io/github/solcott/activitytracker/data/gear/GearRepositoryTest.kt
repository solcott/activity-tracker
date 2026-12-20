package io.github.solcott.activitytracker.data.gear

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActorGearItem
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearMount
import io.github.solcott.activitytracker.lexicon.app.GearSportTotals
import io.github.solcott.activitytracker.lexicon.app.GearStarting
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.GearUsage
import io.github.solcott.activitytracker.lexicon.app.GearView
import io.github.solcott.activitytracker.lexicon.app.GearYearTotals
import io.github.solcott.activitytracker.lexicon.app.GetGear
import io.github.solcott.activitytracker.lexicon.app.MountProblem
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.dataresult.DataError
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.ktor.http.encodeURLParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The athlete's gear (`gear/gear-items`): one `gear.item` per item, in the repo or the tier space of its visibility. */
class GearRepositoryTest {
    private val pds = FakeAthletePds()
    private val created = Instant.parse("2026-10-20T12:00:00Z")
    private val bike = GearItemRecord("Stumpjumper", type = GearType.BIKE, createdAt = created, kind = "mountain")
    private val shoes = GearItemRecord("Speedgoat 5", type = GearType.SHOES, createdAt = created)
    private val helmet = GearItemRecord("Helmet", type = GearType.HELMET, createdAt = created)
    private val photo = NewPhoto(byteArrayOf(1, 2, 3, 4), "image/webp", 4, 3)

    /** The last session [gear] opened, whose outbox [send] drains. */
    private lateinit var session: FakeAthletePds.Session

    /** Sends the queued gear writes. */
    private suspend fun send() = assertEquals(0, session.outbox.drain())

    private suspend fun gear(scope: String? = null): GearRepository {
        val s = pds.session(scope).also { session = it }
        return GearRepository(s.clients, Clock.System, s.feed, s.gearCollections, s.gearSaves, Logger)
    }

    private fun store(place: String, rkey: String, record: GearItemRecord) {
        pds.stored.getOrPut(place) { mutableMapOf() }["${Nsid.GEAR_ITEM}/$rkey"] =
            AtJson.encodeToJsonElement(GearItemRecord.serializer(), record) as JsonObject
    }

    private fun placesOf(rkey: String) = pds.placesOf(Nsid.GEAR_ITEM, rkey)

    @Test
    fun itemsComeFromTheRepoAndEveryTier() = runTest {
        store(pds.repo, "3bike", bike)
        store(Visibility.FOLLOWERS, "3helmet", helmet)
        store(Visibility.MUTUALS, "3skis", GearItemRecord("Skis", type = GearType.SKI, createdAt = created))
        store(Visibility.SELF, "3shoes", shoes)

        val items = gear().items().associateBy { it.rkey }

        assertEquals(
            mapOf(
                "3bike" to Visibility.PUBLIC,
                "3helmet" to Visibility.FOLLOWERS,
                "3skis" to Visibility.MUTUALS,
                "3shoes" to Visibility.SELF,
            ),
            items.mapValues { it.value.visibility },
        )
        assertEquals(bike, items.getValue("3bike").record)
    }

    @Test
    fun anItemInTwoPlacesIsListedOnceAtTheNarrower() = runTest {
        store(pds.repo, "3bike", bike)
        store(Visibility.SELF, "3bike", bike.copy(name = "Stumpy"))

        val item = gear().items().single()

        assertEquals(Visibility.SELF, item.visibility)
        assertEquals("Stumpy", item.record.name)
        assertEquals(setOf(Visibility.PUBLIC, Visibility.SELF), item.places)
    }

    @Test
    fun aNewOnlyMeItemGoesInSelfOnly() = runTest {
        val item = gear().save(null, shoes, Visibility.SELF)
        send()

        assertEquals(setOf(Visibility.SELF), placesOf(item.rkey))
        assertEquals(listOf("put ${Visibility.SELF} ${Nsid.GEAR_ITEM}/${item.rkey}"), pds.writes)
    }

    @Test
    fun onlyMeToPublicKeepsTheRkeyAndLeavesSelf() = runTest {
        val repo = gear()
        val item = repo.save(null, bike, Visibility.SELF)
        send()

        val moved = repo.save(item, bike, Visibility.PUBLIC)
        send()

        assertEquals(item.rkey, moved.rkey)
        assertEquals(setOf(pds.repo), placesOf(item.rkey))
        val key = "${Nsid.GEAR_ITEM}/${item.rkey}"
        assertEquals(listOf("put ${Visibility.SELF} $key", "put ${pds.repo} $key", "delete ${Visibility.SELF} $key"), pds.writes)
    }

    @Test
    fun anEditKeepsFieldsAnotherVersionWroteWhereverItGoes() = runTest {
        // data/outbox: the form builds the item whole; the stored item's unknown fields stay, in place and on a move.
        store(Visibility.SELF, "3bike", bike)
        val key = "${Nsid.GEAR_ITEM}/3bike"
        pds.stored.getValue(Visibility.SELF)[key] =
            JsonObject(pds.stored.getValue(Visibility.SELF).getValue(key) + ("future" to JsonPrimitive("kept")))
        val repo = gear()

        repo.save(repo.items().single(), bike.copy(name = "Stumpy"), Visibility.SELF)
        send()
        assertEquals(JsonPrimitive("kept"), pds.stored.getValue(Visibility.SELF).getValue(key)["future"])

        repo.save(repo.items().single(), bike.copy(name = "Stumpy"), Visibility.PUBLIC)
        send()
        assertEquals(JsonPrimitive("kept"), pds.stored.getValue(pds.repo).getValue(key)["future"])
        assertEquals(JsonPrimitive("Stumpy"), pds.stored.getValue(pds.repo).getValue(key)["name"])
    }

    @Test
    fun anInterruptedMoveKeepsBothAndALaterRunFinishesIt() = runTest {
        val repo = gear()
        store(Visibility.MUTUALS, "3helmet", helmet)
        pds.created += Visibility.MUTUALS
        val item = repo.items().single()

        pds.failSpaceDeletes = true
        repo.save(item, helmet, Visibility.SELF)
        assertTrue(session.outbox.run().failed, "the delete failed after the first write")
        assertEquals(setOf(Visibility.MUTUALS, Visibility.SELF), placesOf("3helmet"))
        val listed = repo.items().single()
        assertEquals(Visibility.SELF, listed.visibility)

        pds.failSpaceDeletes = false
        send()
        assertEquals(setOf(Visibility.SELF), placesOf("3helmet"), "finished without saving again")
    }

    @Test
    fun aSaveOfflineIsListedAtOnceAndSentLater() = runTest {
        val repo = gear()
        pds.pdsUnreachable = true
        val item = repo.save(null, shoes, Visibility.SELF)
        pds.pdsUnreachable = false
        assertEquals(listOf(item.rkey), repo.items().map { it.rkey }, "listed before it's sent")
        assertEquals(emptySet(), placesOf(item.rkey))

        send()
        assertEquals(setOf(Visibility.SELF), placesOf(item.rkey))
        assertEquals(Visibility.SELF, repo.items().single().visibility)
    }

    @Test
    fun theFirstFollowersItemCreatesTheSpace() = runTest {
        val item = gear().save(null, helmet, Visibility.FOLLOWERS)
        send()

        assertEquals(listOf(Visibility.FOLLOWERS), pds.created)
        assertEquals(listOf(Visibility.FOLLOWERS), pds.announced)
        assertEquals(setOf(Visibility.FOLLOWERS), placesOf(item.rkey))
    }

    @Test
    fun aPhotoMovesWithItsItem() = runTest {
        val repo = gear()
        val item = repo.save(null, bike, Visibility.SELF, GearPhotoEdit.Replace(photo))
        send()
        val cid = assertNotNull(item.record.photo).image.ref.link
        assertEquals(HeldPhotos.url(cid), item.photoUrl)
        assertEquals(1, pds.uploads)

        val moved = repo.save(item, bike, Visibility.PUBLIC)
        send()

        assertEquals(2, pds.uploads)
        assertEquals(cid, moved.record.photo?.image?.ref?.link)
        assertTrue(moved.photoUrl!!.contains("com.atproto.sync.getBlob"))
        val stored =
            AtJson.decodeFromJsonElement(
                GearItemRecord.serializer(),
                pds.stored.getValue(pds.repo).getValue("${Nsid.GEAR_ITEM}/${item.rkey}"),
            )
        assertEquals(cid, stored.photo?.image?.ref?.link)
    }

    @Test
    fun aMoveDoesNotTakeAnOlderPhotoLeftWhereItGoes() = runTest {
        val repo = gear()
        val item = repo.save(null, bike, Visibility.SELF, GearPhotoEdit.Replace(photo))
        send()
        val kept = assertNotNull(item.record.photo)
        // An earlier move that stopped partway left a Public copy with the photo the item had then.
        val older = kept.copy(image = kept.image.copy(ref = BlobRef.Link("bafyblobolder")))
        store(pds.repo, item.rkey, bike.copy(photo = older))

        repo.save(repo.items().single(), bike, Visibility.PUBLIC)
        send()

        val stored =
            AtJson.decodeFromJsonElement(
                GearItemRecord.serializer(),
                pds.stored.getValue(pds.repo).getValue("${Nsid.GEAR_ITEM}/${item.rkey}"),
            )
        assertEquals(kept.image.ref.link, stored.photo?.image?.ref?.link, "the item keeps its own photo")
    }

    @Test
    fun aPhotosDescriptionIsSavedChangedAndMovedWithIt() = runTest {
        val repo = gear()
        val described = NewPhoto(byteArrayOf(1, 2, 3, 4), "image/webp", 4, 3, alt = " Blue gravel bike ")
        val item = repo.save(null, bike, Visibility.SELF, GearPhotoEdit.Replace(described))
        send()
        assertEquals("Blue gravel bike", item.record.photo?.alt)
        val cid = assertNotNull(item.record.photo).image.ref.link

        // A new description keeps the photo's blob, and nothing uploads again.
        val redescribed = repo.save(item, bike, Visibility.SELF, GearPhotoEdit.Describe("Gravel bike at the trailhead"))
        send()
        assertEquals(1, pds.uploads)
        assertEquals(cid, redescribed.record.photo?.image?.ref?.link)
        assertEquals("Gravel bike at the trailhead", redescribed.record.photo?.alt)

        // Moving the item takes the description with its photo; clearing it leaves none.
        repo.save(redescribed, bike, Visibility.PUBLIC, GearPhotoEdit.Describe("  "))
        send()
        val stored =
            AtJson.decodeFromJsonElement(
                GearItemRecord.serializer(),
                pds.stored.getValue(pds.repo).getValue("${Nsid.GEAR_ITEM}/${item.rkey}"),
            )
        assertEquals(cid, stored.photo?.image?.ref?.link)
        assertNull(stored.photo?.alt)

        val again = repo.save(repo.items().single(), bike, Visibility.FOLLOWERS, GearPhotoEdit.Describe("Bike"))
        send()
        assertEquals("Bike", again.record.photo?.alt)
        val moved =
            AtJson.decodeFromJsonElement(
                GearItemRecord.serializer(),
                pds.stored.getValue(Visibility.FOLLOWERS).getValue("${Nsid.GEAR_ITEM}/${item.rkey}"),
            )
        assertEquals("Bike", moved.photo?.alt)
    }

    @Test
    fun removingAPhotoDropsIt() = runTest {
        val repo = gear()
        val item = repo.save(null, bike, Visibility.SELF, GearPhotoEdit.Replace(photo))
        send()

        val saved = repo.save(item, bike, Visibility.SELF, GearPhotoEdit.Remove)
        send()

        assertNull(saved.record.photo)
        assertNull(saved.photoUrl)
    }

    @Test
    fun deleteRemovesTheItemFromEveryPlace() = runTest {
        store(pds.repo, "3bike", bike)
        store(Visibility.SELF, "3bike", bike)
        val repo = gear()

        repo.delete(repo.items().single())
        send()

        assertEquals(emptySet(), placesOf("3bike"))
        assertTrue(repo.items().isEmpty())
    }

    @Test
    fun aDeletedItemLeavesItsCollections() = runTest {
        val repo = gear()
        val shoesItem = repo.save(null, shoes, Visibility.PUBLIC)
        send()
        val helmetItem = repo.save(null, helmet, Visibility.PUBLIC)
        send()
        val collections = session.gearCollections
        val kit =
            collections.save(
                null,
                GearCollectionRecord("Race kit", createdAt = created, items = listOf(helmetItem, shoesItem).map { it.uri(pds.did) }),
            )
        send()

        repo.delete(shoesItem)
        send()

        val stored = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GEAR_COLLECTION}/${kit.rkey}")
        assertEquals(listOf(helmetItem.uri(pds.did)), AtJson.decodeFromJsonElement(GearCollectionRecord.serializer(), stored).items)
    }

    @Test
    fun aCollectionsChangeThatCantBeSentYetDoesntHoldTheDelete() = runTest {
        val repo = gear()
        val shoesItem = repo.save(null, shoes, Visibility.PUBLIC)
        send()
        val collections = session.gearCollections
        collections.save(null, GearCollectionRecord("Race kit", createdAt = created, items = listOf(shoesItem.uri(pds.did))))
        send()
        pds.failSpacePuts = true

        repo.delete(shoesItem)
        assertEquals(1, session.outbox.drain(), "leaving the collection waits for the space")

        assertEquals(emptySet(), placesOf(shoesItem.rkey), "the delete went")
        assertEquals(emptyList(), collections.all(repo.items()).single().items, "the deleted item is hidden")
    }

    @Test
    fun anOlderSessionCantSavePrivateGearButCanSavePublic() = runTest {
        val repo = gear(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}")

        assertFailsWith<GearNeedsSignInException> { repo.save(null, shoes, Visibility.SELF) }
        assertTrue(pds.writes.isEmpty())

        val item = repo.save(null, shoes, Visibility.PUBLIC)
        send()
        assertEquals(setOf(pds.repo), placesOf(item.rkey))
        assertNotEquals(true, repo.canSavePrivate)
    }

    private val tarmac = AtUri.of(pds.did, Nsid.GEAR_ITEM, "3tarmac")
    private val totals =
        GearTotals(activities = 3, movingTime = 9_000, distance = 150_000, elevationGain = 900, elevationLoss = 900, days = 2)

    private fun ride(rkey: String) =
        ActivityView(
            uri = AtUri.of(pds.did, Nsid.FEED_ACTIVITY, rkey),
            cid = Cid("bafyrei$rkey"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = ActivityRecord(Sport.RIDE, startedAt = Instant.parse("2026-10-05T07:00:00Z"), elapsedTime = 3600, createdAt = created),
            likeCount = 0,
            commentCount = 0,
            indexedAt = created,
        )

    @Test
    fun usageAsksForTheItemAndParsesItsTotalsAndBreakdowns() = runTest {
        val served =
            GetGear.Output(
                gear = GearView(tarmac, name = "Tarmac", type = GearType.BIKE),
                usage =
                    GearUsage(
                        totals = totals.copy(distance = 2_150_000),
                        bySport = listOf(GearSportTotals(Sport.RIDE, totals = totals)),
                        byYear = listOf(GearYearTotals(2026, totals = totals)),
                        starting = GearStarting(distance = 2_000_000),
                    ),
                retired = false,
                visibility = Visibility.PUBLIC,
            )
        pds.gearUsage[tarmac.value] = served

        assertEquals(served, gear().usage(tarmac))
        assertEquals(listOf("/xrpc/${Nsid.GEAR_GET_GEAR}?uri=${tarmac.value.encodeURLParameter()}"), pds.gearQueries)
    }

    @Test
    fun anItemTheViewerMayNotSeeIsNotFound() = runTest {
        val usage = gear().usageOutcome(tarmac).toList().last()
        assertEquals("NotFound", assertIs<DataError.Api>(assertIs<Outcome.Error>(usage).cause).code)
        val page = gear().activitiesPage(tarmac, null)
        assertEquals("NotFound", assertIs<DataError.Api>(assertIs<Outcome.Error>(page).cause).code)
    }

    @Test
    fun actorGearReadsEveryPage() = runTest {
        pds.actorGear =
            (1..150).map {
                ActorGearItem(
                    GearView(AtUri.of(pds.did, Nsid.GEAR_ITEM, "3g$it"), name = "Item $it", type = GearType.OTHER),
                    totals = totals,
                    retired = false,
                )
            }

        val items = gear().actorGear(pds.did.value)

        assertEquals(150, items.size)
        assertEquals(
            listOf(
                "/xrpc/${Nsid.GEAR_GET_ACTOR_GEAR}?actor=${pds.did.value.encodeURLParameter()}&limit=100",
                "/xrpc/${Nsid.GEAR_GET_ACTOR_GEAR}?actor=${pds.did.value.encodeURLParameter()}&limit=100&cursor=100",
            ),
            pds.gearQueries,
        )
    }

    @Test
    fun activitiesPageSendsTheCursorAndReturnsTheNextOne() = runTest {
        pds.gearActivities[tarmac.value] = (1..40).map { ride("3r$it") }
        val repository = gear()

        val first = assertIs<Outcome.Data<Page<ActivityView, Unit>>>(repository.activitiesPage(tarmac, null)).data
        assertEquals(30, first.items.size)
        assertEquals("30", first.next)
        val second = assertIs<Outcome.Data<Page<ActivityView, Unit>>>(repository.activitiesPage(tarmac, first.next)).data
        assertEquals(listOf("3r31", "3r40"), listOf(second.items.first(), second.items.last()).map { it.uri.rkey })
        assertNull(second.next)
        assertEquals(
            listOf(
                "/xrpc/${Nsid.GEAR_GET_GEAR_ACTIVITIES}?uri=${tarmac.value.encodeURLParameter()}",
                "/xrpc/${Nsid.GEAR_GET_GEAR_ACTIVITIES}?uri=${tarmac.value.encodeURLParameter()}&cursor=30",
            ),
            pds.gearQueries,
        )
    }

    private val march = Instant.parse("2026-03-01T00:00:00Z")
    private val july = Instant.parse("2026-07-01T00:00:00Z")
    private val chain = GearItemRecord("Chain #3", type = GearType.COMPONENT, createdAt = created, kind = "chain")

    private fun storedItem(place: String, rkey: String): GearItemRecord =
        AtJson.decodeFromJsonElement(GearItemRecord.serializer(), pds.stored.getValue(place).getValue("${Nsid.GEAR_ITEM}/$rkey"))

    @Test
    fun mountingAChainOnABikeWritesTheChainOnly() = runTest {
        store(pds.repo, "3tarmac", bike)
        store(pds.repo, "3chain", chain)
        val repo = gear()
        val tarmac = GearItem.uriOf(repo.did, "3tarmac")

        repo.mount(repo.item("3chain")!!, tarmac, march)
        send()

        assertEquals(listOf(GearMount(tarmac, from = march)), storedItem(pds.repo, "3chain").mounts)
        assertEquals(listOf("put ${pds.repo} ${Nsid.GEAR_ITEM}/3chain"), pds.writes)
    }

    @Test
    fun anOverlappingMountIsRefusedBeforeWriting() = runTest {
        val repo = gear()
        val tarmac = GearItem.uriOf(repo.did, "3tarmac")
        store(pds.repo, "3tarmac", bike)
        store(pds.repo, "3stumpy", bike)
        store(pds.repo, "3chain", chain.copy(mounts = listOf(GearMount(tarmac, from = march))))

        val refused =
            assertFailsWith<GearMountException> {
                repo.mount(repo.item("3chain")!!, GearItem.uriOf(repo.did, "3stumpy"), Instant.parse("2026-05-01T00:00:00Z"))
                send()
            }

        assertEquals(MountProblem.OVERLAP, refused.problem)
        assertTrue(pds.writes.isEmpty())
    }

    @Test
    fun aParentThatIsntTheAthletesItemIsRefused() = runTest {
        store(pds.repo, "3chain", chain)
        val repo = gear()

        val refused = assertFailsWith<GearMountException> { repo.mount(repo.item("3chain")!!, GearItem.uriOf(repo.did, "3gone"), march) }

        assertEquals(MountProblem.FOREIGN_PARENT, refused.problem)
    }

    @Test
    fun mountingTheBikeOnItsOwnWheelsetIsALoop() = runTest {
        val repo = gear()
        val tarmac = GearItem.uriOf(repo.did, "3tarmac")
        store(pds.repo, "3tarmac", bike)
        store(pds.repo, "3wheels", chain.copy(name = "Wheels", mounts = listOf(GearMount(tarmac, from = march))))

        val refused = assertFailsWith<GearMountException> { repo.mount(repo.item("3tarmac")!!, GearItem.uriOf(repo.did, "3wheels"), july) }

        assertEquals(MountProblem.LOOP, refused.problem)
    }

    @Test
    fun unmountingEndsTheOpenMount() = runTest {
        val repo = gear()
        val tarmac = GearItem.uriOf(repo.did, "3tarmac")
        store(pds.repo, "3tarmac", bike)
        store(Visibility.SELF, "3chain", chain.copy(mounts = listOf(GearMount(tarmac, from = march))))
        pds.created += Visibility.SELF

        repo.unmount(repo.item("3chain")!!, july)
        send()

        assertEquals(listOf(GearMount(tarmac, from = march, to = july)), storedItem(Visibility.SELF, "3chain").mounts)
    }

    @Test
    fun replacingEndsTheOldMountThenMountsTheNewOne() = runTest {
        val repo = gear()
        val tarmac = GearItem.uriOf(repo.did, "3tarmac")
        store(pds.repo, "3tarmac", bike)
        store(pds.repo, "3chain3", chain.copy(mounts = listOf(GearMount(tarmac, from = march))))
        store(pds.repo, "3chain4", chain.copy(name = "Chain #4"))

        repo.replace(repo.item("3chain3")!!, repo.item("3chain4")!!, july)
        send()

        assertEquals(listOf("put ${pds.repo} ${Nsid.GEAR_ITEM}/3chain3", "put ${pds.repo} ${Nsid.GEAR_ITEM}/3chain4"), pds.writes)
        assertEquals(listOf(GearMount(tarmac, from = march, to = july)), storedItem(pds.repo, "3chain3").mounts)
        assertEquals(listOf(GearMount(tarmac, from = july)), storedItem(pds.repo, "3chain4").mounts)
    }

    @Test
    fun replacingAnItemThatIsntMountedWritesNothing() = runTest {
        store(pds.repo, "3chain3", chain)
        store(pds.repo, "3chain4", chain.copy(name = "Chain #4"))
        val repo = gear()

        val refused = assertFailsWith<GearMountException> { repo.replace(repo.item("3chain3")!!, repo.item("3chain4")!!, july) }

        assertEquals(MountProblem.EMPTY, refused.problem)
        assertTrue(pds.writes.isEmpty())
    }

    @Test
    fun retiringAMountedTireEndsItsMountOnTheRetirementDate() = runTest {
        val repo = gear()
        val wheels = GearItem.uriOf(repo.did, "3wheels")
        store(pds.repo, "3wheels", chain.copy(name = "Wheels"))
        store(pds.repo, "3tire", chain.copy(name = "Tire", mounts = listOf(GearMount(wheels, from = march))))
        val tire = repo.item("3tire")!!

        repo.save(tire, tire.record.copy(retiredAt = july), tire.visibility)
        send()

        assertEquals(listOf(GearMount(wheels, from = march, to = july)), storedItem(pds.repo, "3tire").mounts)
    }
}
