package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.BestEffort
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.INT_CHANNELS
import io.github.solcott.activitytracker.lexicon.app.LAP_CATEGORY_FIELDS
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.Leg
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.StreamChannel
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TierStreams
import io.github.solcott.activitytracker.lexicon.app.VenuePick
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.lexicon.app.channels
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.forTier
import io.github.solcott.activitytracker.lexicon.app.hasMapData
import io.github.solcott.activitytracker.lexicon.app.mergeStreams
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

class DetailCategoryTest {
    @Test
    fun everyRecordFieldHasOneCategoryOrIsCore() {
        val names = ActivityRecord.serializer().descriptor.let { d -> (0 until d.elementsCount).map { d.getElementName(it) } }
        // The marks of typed figures are the one field split between categories, each mark going with its figure.
        val categorized = DetailCategory.SUMMARY_FIELDS.map { it.name }.filterNot { it == DetailCategory.TYPED_FIGURES }
        assertEquals(categorized.size, categorized.toSet().size, "a summary field in two categories")
        assertEquals(emptySet(), categorized.toSet() intersect DetailCategory.CORE_RECORD_FIELDS)
        assertEquals(
            emptySet(),
            names.toSet() - categorized.toSet() - DetailCategory.CORE_RECORD_FIELDS - DetailCategory.TYPED_FIGURES,
            "uncategorized record fields",
        )
        assertTrue(DetailCategory.SUMMARY_FIELDS.all { it.category in DetailCategory.all })
    }

    @Test
    fun detailsRecordMirrorsTheSummaryFields() {
        val names = ActivityDetailsRecord.serializer().descriptor.let { d -> (0 until d.elementsCount).map { d.getElementName(it) } }
        assertEquals(DetailCategory.SUMMARY_FIELDS.map { it.name }.toSet() + setOf("activity", "createdAt", "\$type"), names.toSet())
    }

    @Test
    fun everyChannelHasOneCategoryOrIsCore() {
        val channels = ActivityStreamData.INT_CHANNELS.map { it.token } + STRUCTURED_CHANNELS
        val categorized = DetailCategory.CHANNELS.values.flatten()
        assertEquals(categorized.size, categorized.toSet().size, "a channel in two categories")
        assertEquals(emptySet(), categorized.toSet() intersect DetailCategory.CORE_CHANNELS)
        assertEquals(emptySet(), channels.toSet() - categorized.toSet() - DetailCategory.CORE_CHANNELS, "uncategorized channels")
    }

    @Test
    fun runningFormIsCadenceWithoutCadenceItself() {
        assertEquals(
            setOf(
                StreamChannel.VERTICAL_OSCILLATION,
                StreamChannel.STANCE_TIME,
                StreamChannel.STEP_LENGTH,
                StreamChannel.VERTICAL_RATIO,
                StreamChannel.STANCE_TIME_BALANCE,
                StreamChannel.LEG_SPRING_STIFFNESS,
            ),
            DetailCategory.RUNNING_FORM_CHANNELS,
        )
    }

    @Test
    fun everyLapAndLegFieldHasOneCategoryOrIsCore() {
        val categorized = DetailCategory.LAP_FIELDS.values.flatten()
        assertEquals(categorized.size, categorized.toSet().size)
        for (descriptor in listOf(Lap.serializer().descriptor, Leg.serializer().descriptor)) {
            val names = (0 until descriptor.elementsCount).map { descriptor.getElementName(it) }.toSet()
            assertEquals(emptySet(), names - categorized.toSet() - DetailCategory.CORE_LAP_FIELDS, "uncategorized ${descriptor.serialName}")
        }
    }

    @Test
    fun lapCategoryFieldsAreTheCategorizedOnesAndEachReadsAndWritesItsOwn() {
        assertEquals(DetailCategory.LAP_FIELDS.values.flatten().toSet(), LAP_CATEGORY_FIELDS.map { it.name }.toSet())
        for (field in LAP_CATEGORY_FIELDS) {
            val lap = field.lapWith(Lap(start = 0, elapsed = 60), 7)
            assertEquals(JsonPrimitive(7), AtJson.encodeToJsonElement(Lap.serializer(), lap).jsonObject[field.name], field.name)
            assertEquals(7, field.ofLap(lap), field.name)
            val leg = field.legWith(Leg(start = 0, elapsed = 60, sport = "run"), 7)
            assertEquals(JsonPrimitive(7), AtJson.encodeToJsonElement(Leg.serializer(), leg).jsonObject[field.name], field.name)
            assertEquals(7, field.ofLeg(leg), field.name)
        }
    }

    @Test
    fun localMidnightUsesTheOffset() {
        // 06:12 at UTC-7 is 13:12Z; local midnight is 07:00Z.
        assertEquals(
            Instant.parse("2026-03-04T07:00:00Z"),
            DetailCategory.localMidnight(Instant.parse("2026-03-04T13:12:00Z"), utcOffset = -420),
        )
        // 00:30 at UTC+9 is the previous day in UTC.
        assertEquals(
            Instant.parse("2026-03-03T15:00:00Z"),
            DetailCategory.localMidnight(Instant.parse("2026-03-03T15:30:00Z"), utcOffset = 540),
        )
        assertEquals(Instant.parse("2026-03-04T00:00:00Z"), DetailCategory.localMidnight(Instant.parse("2026-03-04T13:12:00Z"), null))
    }

    @Test
    fun splitAndOverlayRoundTrip() {
        val categories =
            mapOf(
                DetailCategory.HEART_RATE to Visibility.SELF,
                DetailCategory.POWER to Visibility.FOLLOWERS,
                DetailCategory.START_TIME to Visibility.SELF,
            )
        val stored = DetailCategory.recordFor(RIDE, Visibility.PUBLIC, categories)
        assertNull(stored.avgHeartRate)
        assertNull(stored.avgPower)
        assertEquals(150L, stored.avgSpeed)
        assertEquals(Instant.parse("2026-03-04T07:00:00Z"), stored.startedAt)

        val details = DetailCategory.detailsFor(RIDE, URI, Visibility.PUBLIC, categories)
        assertEquals(setOf(Visibility.FOLLOWERS, Visibility.SELF), details.keys)
        assertEquals(240, details.getValue(Visibility.FOLLOWERS).avgPower)
        assertNull(details.getValue(Visibility.FOLLOWERS).avgHeartRate)
        assertEquals(RIDE.startedAt, details.getValue(Visibility.SELF).startedAt)

        val ordered = Visibility.all.mapNotNull { details[it] }
        assertEquals(RIDE, effectiveRecord(stored, ordered))
        // A follower gets only the followers tier.
        val follower = effectiveRecord(stored, listOfNotNull(details[Visibility.FOLLOWERS]))
        assertEquals(240, follower.avgPower)
        assertNull(follower.avgHeartRate)
    }

    @Test
    fun cragPickSplitsAndMergesLikeThePolyline() {
        val climb =
            RIDE.copy(sport = Sport.CLIMB, crag = CragPick(site = AtUri("at://did:plc:importer/app.activitytracker.feed.site/osm-way-1")))
        val categories = mapOf(DetailCategory.MAP to Visibility.FOLLOWERS)
        val stored = DetailCategory.recordFor(climb, Visibility.PUBLIC, categories)
        assertNull(stored.crag)
        assertNull(stored.polyline)
        val details = DetailCategory.detailsFor(climb, URI, Visibility.PUBLIC, categories)
        assertEquals(climb.crag, details.getValue(Visibility.FOLLOWERS).crag)
        assertEquals(climb, effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS))))
        // Map at the activity's tier keeps the pick, an empty one included, in the public record.
        val none = climb.copy(crag = CragPick())
        assertEquals(CragPick(), DetailCategory.recordFor(none, Visibility.PUBLIC, emptyMap()).crag)
    }

    @Test
    fun venuePickSplitsAndMergesLikeThePolyline() {
        val swim =
            RIDE.copy(
                sport = Sport.SWIM,
                polyline = null,
                polylineGaps = null,
                venue = VenuePick(site = AtUri("at://did:plc:importer/app.activitytracker.feed.site/osm-way-7")),
            )
        val categories = mapOf(DetailCategory.MAP to Visibility.FOLLOWERS)
        val stored = DetailCategory.recordFor(swim, Visibility.PUBLIC, categories)
        assertNull(stored.venue)
        val details = DetailCategory.detailsFor(swim, URI, Visibility.PUBLIC, categories)
        assertEquals(swim.venue, details.getValue(Visibility.FOLLOWERS).venue)
        assertEquals(swim, effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS))))
        assertNull(effectiveRecord(stored, emptyList()).venue)
        // Map at the activity's tier keeps the pick in the activity record, with no details record for it.
        val atTier = mapOf(DetailCategory.MAP to Visibility.FOLLOWERS)
        assertEquals(swim.venue, DetailCategory.recordFor(swim, Visibility.FOLLOWERS, atTier).venue)
        assertTrue(DetailCategory.detailsFor(swim, URI, Visibility.FOLLOWERS, atTier).isEmpty())
    }

    @Test
    fun aTracklessSwimWithAVenuePickHasMapDataAndWithoutOneHasNone() {
        val swim = RIDE.copy(sport = Sport.SWIM, polyline = null, polylineGaps = null)
        assertFalse(DetailCategory.hasMapData(swim))
        assertFalse(DetailCategory.hasMapData(swim.copy(venue = VenuePick())))
        assertTrue(
            DetailCategory.hasMapData(
                swim.copy(venue = VenuePick(site = AtUri("at://did:plc:importer/app.activitytracker.feed.site/osm-way-7"))),
            ),
        )
        assertTrue(DetailCategory.hasMapData(RIDE.copy(polyline = "abc")))
    }

    @Test
    fun followersGearOnAPublicRideMovesToTheFollowersDetails() {
        val ride = RIDE.copy(gear = listOf(BIKE, HELMET))
        val categories = DetailCategory.all.associateWith { Visibility.PUBLIC } + (DetailCategory.GEAR to Visibility.FOLLOWERS)
        val stored = DetailCategory.recordFor(ride, Visibility.PUBLIC, categories)
        assertNull(stored.gear)
        val details = DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, categories)
        assertEquals(setOf(Visibility.FOLLOWERS), details.keys)
        assertEquals(listOf(BIKE, HELMET), details.getValue(Visibility.FOLLOWERS).gear)
        // An admitted viewer gets it back; a stranger doesn't.
        assertEquals(ride, effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS))))
        assertNull(effectiveRecord(stored, emptyList()).gear)
    }

    @Test
    fun followersTicksOnAPublicClimbMoveToTheFollowersDetailsAndMergeBack() {
        val tick =
            Tick(
                route = StrongRef(AtUri("at://did:plc:importer/${Nsid.FEED_ROUTE}/osm-node-1"), Cid("bafyroute")),
                result = TickResult.REDPOINT,
            )
        val climb = RIDE.copy(sport = Sport.CLIMB, ticks = listOf(tick))
        val categories = mapOf(DetailCategory.TICKS to Visibility.FOLLOWERS)
        assertEquals(Visibility.PUBLIC, DetailCategory.tiers(Visibility.PUBLIC, emptyMap())[DetailCategory.TICKS])
        val stored = DetailCategory.recordFor(climb, Visibility.PUBLIC, categories)
        assertNull(stored.ticks)
        val details = DetailCategory.detailsFor(climb, URI, Visibility.PUBLIC, categories)
        assertEquals(setOf(Visibility.FOLLOWERS), details.keys)
        assertEquals(listOf(tick), details.getValue(Visibility.FOLLOWERS).ticks)
        assertEquals(climb, effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS))))
        assertNull(effectiveRecord(stored, emptyList()).ticks)
        // At the activity's tier when unset, so they stay on the record.
        assertEquals(listOf(tick), DetailCategory.recordFor(climb, Visibility.PUBLIC, emptyMap()).ticks)
    }

    @Test
    fun setsTheirPictureAndTheirEditedMarkGoWithTheSetsCategory() {
        val sets = listOf(WorkoutSet(category = "squat", reps = 10, weight = 80_000))
        val session =
            RIDE.copy(
                sport = Sport.STRENGTH,
                setPreview = listOf(CardSet(category = "squat", reps = 10, weight = 80_000)),
                setCount = 1,
                setVolume = 800_000,
            )
        val data = STREAMS.copy(sets = sets, setsEdited = true)
        // Unset, they follow the activity.
        assertEquals(session.setPreview, DetailCategory.recordFor(session, Visibility.PUBLIC, emptyMap()).setPreview)
        assertEquals(sets, DetailCategory.streamsFor(data, Visibility.PUBLIC, emptyMap()).getValue(Visibility.PUBLIC).sets)

        val followers = mapOf(DetailCategory.SETS to Visibility.FOLLOWERS)
        val stored = DetailCategory.recordFor(session, Visibility.PUBLIC, followers)
        assertEquals(listOf(null, null, null), listOf(stored.setPreview, stored.setCount, stored.setVolume))
        val details = DetailCategory.detailsFor(session, URI, Visibility.PUBLIC, followers)
        assertEquals(setOf(Visibility.FOLLOWERS), details.keys)
        assertEquals(session, effectiveRecord(stored, details.values.toList()))
        val parts = DetailCategory.streamsFor(data, Visibility.PUBLIC, followers)
        assertNull(parts.getValue(Visibility.PUBLIC).sets)
        assertNull(parts.getValue(Visibility.PUBLIC).setsEdited, "a viewer who can't see the sets can't tell they were edited")
        assertEquals(listOf(StreamChannel.SETS), parts.getValue(Visibility.FOLLOWERS).channels)
        assertEquals(data, mergeStreams(Visibility.all.mapNotNull { parts[it] }))
        val tiers = DetailCategory.currentTiers(Visibility.PUBLIC, stored, emptyList(), parts.map { TierStreams(it.key, it.value) })
        assertEquals(Visibility.FOLLOWERS, tiers[DetailCategory.SETS])

        // Narrowed later: gathered from both places, then split again, they're in the narrower place alone.
        val self = mapOf(DetailCategory.SETS to Visibility.SELF)
        val narrowed = DetailCategory.streamsFor(data, Visibility.PUBLIC, self)
        assertEquals(setOf(Visibility.SELF), narrowed.filterValues { it.sets != null || it.setsEdited != null }.keys)
        assertEquals(setOf(Visibility.SELF), DetailCategory.detailsFor(session, URI, Visibility.PUBLIC, self).keys)
    }

    @Test
    fun recordedLengthsStayWithTheLengthsTheyReplace() {
        val lengths = listOf(Length(start = 0, elapsed = 30), Length(start = 30, elapsed = 30))
        val recorded = listOf(Length(start = 0, elapsed = 60))
        val data = STREAMS.copy(lengths = lengths, recordedLengths = recorded)
        val hidden = mapOf(DetailCategory.HEART_RATE to Visibility.SELF)
        val parts = DetailCategory.streamsFor(data, Visibility.PUBLIC, hidden)
        assertEquals(recorded, parts.getValue(Visibility.PUBLIC).recordedLengths)
        assertNull(parts.getValue(Visibility.SELF).recordedLengths)
        assertEquals(data, mergeStreams(Visibility.all.mapNotNull { parts[it] }))
        // An older activity's lengths, narrower than its record, take what was recorded with them.
        assertNull(data.forTier(DetailCategory.all.toSet(), core = false)?.recordedLengths)
        // A narrower place's own lengths say whether they were corrected.
        val restored = ActivityStreamData(time = emptyList(), lengths = recorded)
        assertNull(mergeStreams(listOf(data, restored))?.recordedLengths)
    }

    @Test
    fun mergingAPartWithNoSamplesKeepsBothParts() {
        val sets = listOf(WorkoutSet(category = "squat", reps = 10))
        val laps = ActivityStreamData(time = emptyList(), laps = listOf(Lap(start = 0, elapsed = 60)))
        val narrow = ActivityStreamData(time = emptyList(), sets = sets)
        assertEquals(laps.copy(sets = sets), mergeStreams(listOf(laps, narrow)))
        // Samples only in the narrower part keep their own times.
        val heart = ActivityStreamData(time = listOf(0, 5), heartRate = listOf(120, 130))
        assertEquals(laps.copy(time = listOf(0, 5), heartRate = listOf(120, 130)), mergeStreams(listOf(laps, heart)))
        // And only in the wider one.
        assertEquals(heart.copy(sets = sets), mergeStreams(listOf(heart, narrow)))
    }

    @Test
    fun narrowerSpeedAndDiveTakeTheirFeedCardPreviewsWithThem() {
        val ride = RIDE.copy(lapSpeeds = listOf(3_300, 3_400), depthProfile = listOf(0, 900, 0))
        val categories =
            DetailCategory.all.associateWith { Visibility.PUBLIC } +
                mapOf(DetailCategory.SPEED to Visibility.FOLLOWERS, DetailCategory.DIVE to Visibility.SELF)
        val stored = DetailCategory.recordFor(ride, Visibility.PUBLIC, categories)
        assertNull(stored.lapSpeeds)
        assertNull(stored.depthProfile)
        val details = DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, categories)
        assertEquals(listOf(3_300L, 3_400L), details.getValue(Visibility.FOLLOWERS).lapSpeeds)
        assertEquals(listOf(0L, 900L, 0L), details.getValue(Visibility.SELF).depthProfile)
        // A follower gets the splits but not the depth line.
        val follower = effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS)))
        assertEquals(listOf(3_300L, 3_400L), follower.lapSpeeds)
        assertNull(follower.depthProfile)
    }

    @Test
    fun aNarrowerHeartRateAndPowerTakeTheirPicturesWithThem() {
        val ride = RIDE.copy(heartRateProfile = listOf(110, 0, 140), powerProfile = listOf(180, 210), lengthTimes = listOf(31, 32))
        val public = DetailCategory.all.associateWith { Visibility.PUBLIC }
        assertEquals(ride.heartRateProfile, DetailCategory.recordFor(ride, Visibility.PUBLIC, public).heartRateProfile)
        val followers = public + mapOf(DetailCategory.HEART_RATE to Visibility.FOLLOWERS, DetailCategory.POWER to Visibility.SELF)
        val stored = DetailCategory.recordFor(ride, Visibility.PUBLIC, followers)
        assertNull(stored.heartRateProfile)
        assertNull(stored.powerProfile)
        // Core, so it stays with the activity.
        assertEquals(listOf(31, 32), stored.lengthTimes)
        val details = DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, followers)
        val follower = effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS)))
        assertEquals(listOf(110, 0, 140), follower.heartRateProfile)
        assertNull(follower.powerProfile)
        // Narrowed later: gathered from where it was, then split again, it is in the narrower place alone.
        val narrowed = public + (DetailCategory.HEART_RATE to Visibility.SELF)
        val moved = DetailCategory.detailsFor(follower, URI, Visibility.PUBLIC, narrowed)
        assertEquals(setOf(Visibility.SELF), moved.filterValues { it.heartRateProfile != null }.keys)
        assertNull(DetailCategory.recordFor(follower, Visibility.PUBLIC, narrowed).heartRateProfile)
    }

    @Test
    fun aTypedFiguresMarkGoesWhereItsFigureDoes() {
        val typed = listOf("distance", "avgHeartRate", "avgPower", "calories")
        val ride = RIDE.copy(recordedDistance = 29_000, typedFigures = typed)
        val public = DetailCategory.all.associateWith { Visibility.PUBLIC }
        assertEquals(typed, DetailCategory.recordFor(ride, Visibility.PUBLIC, public).typedFigures)

        val oneHidden = public + (DetailCategory.HEART_RATE to Visibility.SELF)
        assertEquals(listOf("distance", "avgPower", "calories"), DetailCategory.recordFor(ride, Visibility.PUBLIC, oneHidden).typedFigures)
        val self = DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, oneHidden)
        assertEquals(listOf("avgHeartRate"), self.getValue(Visibility.SELF).typedFigures)

        val twoHidden = oneHidden + (DetailCategory.POWER to Visibility.FOLLOWERS)
        val stored = DetailCategory.recordFor(ride, Visibility.PUBLIC, twoHidden)
        assertEquals(listOf("distance", "calories"), stored.typedFigures)
        assertEquals(29_000, stored.recordedDistance, "core, as distance is")
        val details = DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, twoHidden)
        val follower = effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS)))
        assertEquals(setOf("distance", "calories", "avgPower"), follower.typedFigures?.toSet())
        val all = effectiveRecord(stored, listOf(details.getValue(Visibility.FOLLOWERS), details.getValue(Visibility.SELF)))
        assertEquals(typed.toSet(), all.typedFigures?.toSet())
        // Widened again, whole; and nothing hidden is named by a record wider than its figure.
        assertEquals(typed.toSet(), DetailCategory.recordFor(all, Visibility.PUBLIC, public).typedFigures?.toSet())
        for ((tier, held) in details) for (mark in held.typedFigures.orEmpty()) {
            val category = if (mark == "avgPower") DetailCategory.POWER else DetailCategory.HEART_RATE
            assertEquals(tier, twoHidden[category], mark)
        }
    }

    @Test
    fun theRecordedStartGoesWhereTheStartDoes() {
        val recorded = RecordedStart(at = RIDE.startedAt - 7.hours, utcOffset = -420)
        val ride = RIDE.copy(recordedStart = recorded)
        val public = DetailCategory.all.associateWith { Visibility.PUBLIC }
        assertEquals(recorded, DetailCategory.recordFor(ride, Visibility.PUBLIC, public).recordedStart)
        assertEquals(emptyMap(), DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, public))

        val hidden = public + (DetailCategory.START_TIME to Visibility.SELF)
        val stored = DetailCategory.recordFor(ride, Visibility.PUBLIC, hidden)
        assertNull(stored.recordedStart, "nothing wider says the time was changed")
        val self = DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, hidden).getValue(Visibility.SELF)
        assertEquals(recorded, self.recordedStart)

        // Shown again, whole.
        val whole = effectiveRecord(stored, listOf(self))
        assertEquals(ride, DetailCategory.recordFor(whole, Visibility.PUBLIC, public))
    }

    @Test
    fun aRestoredStartIsNotMarkedByAnOlderCopyOfTheRecord() {
        // A move cut short: the narrower place already has the start as recorded, the record still the corrected one.
        val old = RIDE.copy(recordedStart = RecordedStart(at = RIDE.startedAt - 7.hours))
        val details = ActivityDetailsRecord(activity = URI, startedAt = RIDE.startedAt - 7.hours, createdAt = RIDE.createdAt)
        assertNull(effectiveRecord(old, listOf(details)).recordedStart)
    }

    @Test
    fun aMarkThisVersionDoesntKnowStaysOnItsRecord() {
        val ride = RIDE.copy(typedFigures = listOf("avgHeartRate", "snowDepth"))
        val hidden = DetailCategory.all.associateWith { Visibility.SELF }
        assertEquals(listOf("snowDepth"), DetailCategory.recordFor(ride, Visibility.PUBLIC, hidden).typedFigures)
        assertEquals(
            listOf("avgHeartRate"),
            DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, hidden).getValue(Visibility.SELF).typedFigures,
        )
    }

    @Test
    fun bestEffortsGoWithANarrowerPaceAndSpeed() {
        val run = RIDE.copy(bestEfforts = listOf(BestEffort(distance = 5_000, seconds = 1_290)))
        val categories = DetailCategory.all.associateWith { Visibility.PUBLIC } + (DetailCategory.SPEED to Visibility.SELF)
        assertNull(DetailCategory.recordFor(run, Visibility.PUBLIC, categories).bestEfforts)
        val details = DetailCategory.detailsFor(run, URI, Visibility.PUBLIC, categories)
        assertEquals(listOf(BestEffort(distance = 5_000, seconds = 1_290)), details.getValue(Visibility.SELF).bestEfforts)
        // Kept with the activity when Pace/Speed is as wide as it.
        val public = DetailCategory.all.associateWith { Visibility.PUBLIC }
        assertEquals(run.bestEfforts, DetailCategory.recordFor(run, Visibility.PUBLIC, public).bestEfforts)
    }

    @Test
    fun gearNeverSetStartsAtOnlyMe() {
        val ride = RIDE.copy(gear = listOf(BIKE))
        assertEquals(Visibility.SELF, DetailCategory.tiers(Visibility.PUBLIC, emptyMap())[DetailCategory.GEAR])
        assertEquals(Visibility.PUBLIC, DetailCategory.tiers(Visibility.PUBLIC, emptyMap())[DetailCategory.POWER])
        assertNull(DetailCategory.recordFor(ride, Visibility.PUBLIC, emptyMap()).gear)
        assertEquals(listOf(BIKE), DetailCategory.detailsFor(ride, URI, Visibility.PUBLIC, emptyMap()).getValue(Visibility.SELF).gear)
    }

    @Test
    fun narrowingTheActivityDragsGear() {
        val ride = RIDE.copy(gear = listOf(BIKE))
        val categories = mapOf(DetailCategory.GEAR to Visibility.FOLLOWERS)
        assertEquals(Visibility.MUTUALS, DetailCategory.tiers(Visibility.MUTUALS, categories)[DetailCategory.GEAR])
        assertEquals(listOf(BIKE), DetailCategory.recordFor(ride, Visibility.MUTUALS, categories).gear)
        assertEquals(emptyMap(), DetailCategory.detailsFor(ride, URI, Visibility.MUTUALS, categories))
        assertEquals(
            Visibility.MUTUALS,
            DetailCategory.currentTiers(Visibility.MUTUALS, ride, emptyList(), emptyList())[DetailCategory.GEAR],
        )
    }

    @Test
    fun nothingHiddenMeansNoDetails() {
        assertEquals(emptyMap(), DetailCategory.detailsFor(RIDE, URI, Visibility.FOLLOWERS, emptyMap()))
        assertEquals(RIDE, DetailCategory.recordFor(RIDE, Visibility.FOLLOWERS, mapOf(DetailCategory.POWER to Visibility.PUBLIC)))
    }

    @Test
    fun streamsSplitByTierAndMergeBack() {
        val categories = mapOf(DetailCategory.HEART_RATE to Visibility.SELF)
        val parts = DetailCategory.streamsFor(STREAMS, Visibility.PUBLIC, categories)
        assertEquals(setOf(Visibility.PUBLIC, Visibility.SELF), parts.keys)
        val public = parts.getValue(Visibility.PUBLIC)
        assertNull(public.heartRate)
        assertEquals(STREAMS.speed, public.speed)
        assertEquals(STREAMS.altitude, public.altitude)
        assertNull(public.laps!!.first().avgHeartRate)
        assertEquals(3, public.laps.first().distance)
        val self = parts.getValue(Visibility.SELF)
        assertEquals(listOf(StreamChannel.HEART_RATE, StreamChannel.LAPS), self.channels)
        assertEquals(Lap(start = 0, elapsed = 60, avgHeartRate = 140, maxHeartRate = 160), self.laps!!.first())

        assertEquals(STREAMS, mergeStreams(Visibility.all.mapNotNull { parts[it] }))
        assertEquals(public, mergeStreams(listOf(public)))
    }

    @Test
    fun allAtOneTierIsOneRecord() {
        val parts = DetailCategory.streamsFor(STREAMS, Visibility.MUTUALS, DetailCategory.all.associateWith { Visibility.PUBLIC })
        assertEquals(mapOf(Visibility.MUTUALS to STREAMS), parts)
    }

    @Test
    fun mergeAlignsDifferentTimes() {
        val wide = ActivityStreamData(time = listOf(0, 1, 2, 3), speed = listOf(1, 2, 3, 4))
        val narrow = ActivityStreamData(time = listOf(0, 2), heartRate = listOf(100, 120))
        assertEquals(listOf(100, 100, 120, 120), mergeStreams(listOf(wide, narrow))!!.heartRate)
    }

    @Test
    fun currentTiersOfAnOldActivity() {
        val tiers =
            DetailCategory.currentTiers(
                Visibility.PUBLIC,
                RIDE,
                details = emptyList(),
                parts = listOf(TierStreams(Visibility.SELF, STREAMS)),
            )
        assertEquals(Visibility.SELF, tiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.SELF, tiers[DetailCategory.SPEED])
        assertEquals(Visibility.PUBLIC, tiers[DetailCategory.CALORIES])
        assertEquals(Visibility.PUBLIC, tiers[DetailCategory.START_TIME])
        assertNull(tiers[DetailCategory.DIVE])
    }

    @Test
    fun currentTiersOfASplitActivity() {
        val categories = mapOf(DetailCategory.HEART_RATE to Visibility.SELF, DetailCategory.START_TIME to Visibility.MUTUALS)
        val details = DetailCategory.detailsFor(RIDE, URI, Visibility.PUBLIC, categories).map { (tier, d) -> DetailsView(tier, record = d) }
        val parts = DetailCategory.streamsFor(STREAMS, Visibility.PUBLIC, categories).map { (tier, data) -> TierStreams(tier, data) }
        val tiers =
            DetailCategory.currentTiers(Visibility.PUBLIC, DetailCategory.recordFor(RIDE, Visibility.PUBLIC, categories), details, parts)
        assertEquals(Visibility.SELF, tiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.MUTUALS, tiers[DetailCategory.START_TIME])
        assertEquals(Visibility.PUBLIC, tiers[DetailCategory.POWER])
    }

    @Test
    fun currentTiersFromServedPartsOfAnOldActivity() {
        val view =
            ActivityView(
                uri = URI,
                cid = Cid("bafyrei"),
                author = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test")),
                record = RIDE,
                likeCount = 0,
                commentCount = 0,
                indexedAt = RIDE.createdAt,
            )
        // An AppView from before categories: no parts, one visibility.
        val old =
            GetActivityStreams.Output(
                URI,
                visibility = Visibility.SELF,
                channels = listOf(StreamChannel.HEART_RATE, StreamChannel.SPEED),
                data = STREAMS,
            )
        val tiers = DetailCategory.currentTiers(Visibility.PUBLIC, view, old)
        assertEquals(Visibility.SELF, tiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.SELF, tiers[DetailCategory.SPEED])
        assertEquals(Visibility.PUBLIC, tiers[DetailCategory.POWER])
        assertEquals(Visibility.PUBLIC, tiers[DetailCategory.CALORIES])

        val split =
            old.copy(
                visibility = Visibility.PUBLIC,
                parts =
                    listOf(
                        GetActivityStreams.StreamsPart(Visibility.PUBLIC, channels = listOf(StreamChannel.SPEED)),
                        GetActivityStreams.StreamsPart(Visibility.FOLLOWERS, channels = listOf(StreamChannel.HEART_RATE)),
                    ),
            )
        val withDetails =
            view.copy(
                details =
                    listOf(DetailsView(Visibility.MUTUALS, record = ActivityDetailsRecord(URI, createdAt = RIDE.createdAt, calories = 1))),
            )
        val splitTiers = DetailCategory.currentTiers(Visibility.PUBLIC, withDetails, split)
        assertEquals(Visibility.FOLLOWERS, splitTiers[DetailCategory.HEART_RATE])
        assertEquals(Visibility.PUBLIC, splitTiers[DetailCategory.SPEED])
        assertEquals(Visibility.PUBLIC, splitTiers[DetailCategory.CALORIES], "on the record and a details record: the widest")
        assertEquals(
            Visibility.MUTUALS,
            DetailCategory.currentTiers(Visibility.PUBLIC, withDetails.copy(record = RIDE.copy(calories = null)), split)[
                    DetailCategory.CALORIES],
        )
    }

    @Test
    fun effectiveRecordOfAViewLaysItsDetailsOver() {
        val stored = DetailCategory.recordFor(RIDE, Visibility.PUBLIC, mapOf(DetailCategory.HEART_RATE to Visibility.SELF))
        val details = DetailCategory.detailsFor(RIDE, URI, Visibility.PUBLIC, mapOf(DetailCategory.HEART_RATE to Visibility.SELF))
        val view =
            ActivityView(
                uri = URI,
                cid = Cid("bafyrei"),
                author = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test")),
                record = stored,
                likeCount = 0,
                commentCount = 0,
                indexedAt = RIDE.createdAt,
            )
        assertNull(view.effectiveRecord().avgHeartRate)
        assertEquals(RIDE, view.copy(details = details.map { (t, d) -> DetailsView(t, record = d) }).effectiveRecord())
    }

    private companion object {
        val STRUCTURED_CHANNELS =
            listOf(
                StreamChannel.GEARS,
                StreamChannel.GAS_SWITCHES,
                StreamChannel.DIVE_ALERTS,
                StreamChannel.TANK_PRESSURES,
                StreamChannel.LAPS,
                StreamChannel.LENGTHS,
                StreamChannel.SETS,
                StreamChannel.LEGS,
            )
        val URI = AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3k")
        val BIKE = AtUri("at://did:plc:alice/${Nsid.GEAR_ITEM}/3bike")
        val HELMET = AtUri("at://did:plc:alice/${Nsid.GEAR_ITEM}/3helmet")
        val RIDE =
            ActivityRecord(
                sport = "ride",
                startedAt = Instant.parse("2026-03-04T13:12:00Z"),
                elapsedTime = 3600,
                createdAt = Instant.parse("2026-03-04T15:00:00Z"),
                distance = 30000,
                avgSpeed = 150,
                avgHeartRate = 150,
                maxHeartRate = 180,
                avgPower = 240,
                calories = 800,
                utcOffset = -420,
            )
        val STREAMS =
            ActivityStreamData(
                time = listOf(0, 1, 2),
                altitude = listOf(100, 101, 102),
                speed = listOf(1, 2, 3),
                heartRate = listOf(120, 130, 140),
                laps = listOf(Lap(start = 0, elapsed = 60, distance = 3, avgSpeed = 5, avgHeartRate = 140, maxHeartRate = 160)),
            )
    }
}
