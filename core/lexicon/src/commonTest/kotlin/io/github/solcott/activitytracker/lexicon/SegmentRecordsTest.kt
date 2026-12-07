package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.ElevationProfile
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardBracketsRecord
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardPeriod
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.MIME_TYPE
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.MayorPeriod
import io.github.solcott.activitytracker.lexicon.app.NotRanked
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathOneWay
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PathSection
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentClimbs
import io.github.solcott.activitytracker.lexicon.app.SegmentElevationSource
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStarRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackData
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackPiece
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentViewerState
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.groupKey
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** `feed.segment`, its views, `feed.segmentTrack`, its data blob and `actor.segmentPrefs` as `AtJson` writes and reads them. */
class SegmentRecordsTest {
    @Test
    fun segmentTrackAndPrefsRoundTrip() {
        val activity = AtUri.of(Did("did:plc:alice"), Nsid.FEED_ACTIVITY, "3l2abcdefgh22")
        val record =
            SegmentTrackRecord(
                activity = activity,
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
                zonesRevision = "3l2abcdefgh33",
                data = BlobRef(ref = BlobRef.Link("bafkreidata"), mimeType = SegmentTrackRecord.MIME_TYPE, size = 120),
            )
        val json = AtJson.encodeToJsonElement(SegmentTrackRecord.serializer(), record).jsonObject
        assertEquals(Nsid.FEED_SEGMENT_TRACK, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(SegmentTrackRecord.serializer(), json))
        val bare =
            AtJson.decodeFromString(
                SegmentTrackRecord.serializer(),
                """{"${'$'}type":"${Nsid.FEED_SEGMENT_TRACK}","activity":"$activity","createdAt":"2026-10-15T12:00:00Z","later":1}""",
            )
        assertNull(bare.zonesRevision)

        val data =
            SegmentTrackData(
                listOf(
                    SegmentTrackPiece(lat = listOf(515_000_000), lng = listOf(-1_275_000), t = listOf(0L), alt = listOf(null)),
                    SegmentTrackPiece(lat = listOf(515_100_000), lng = listOf(-1_265_000), t = listOf(600L)),
                ),
            )
        val dataJson = AtJson.encodeToJsonElement(SegmentTrackData.serializer(), data).jsonObject
        assertFalse("alt" in dataJson["pieces"]!!.jsonArray[1].jsonObject)
        assertEquals(data, AtJson.decodeFromJsonElement(SegmentTrackData.serializer(), dataJson))

        val prefs = SegmentPrefsRecord(matching = true, updatedAt = Instant.parse("2026-10-15T12:00:00Z"))
        val prefsJson = AtJson.encodeToJsonElement(SegmentPrefsRecord.serializer(), prefs).jsonObject
        assertEquals(Nsid.ACTOR_SEGMENT_PREFS, prefsJson["\$type"]?.jsonPrimitive?.content)
        assertEquals(prefs, AtJson.decodeFromJsonElement(SegmentPrefsRecord.serializer(), prefsJson))
    }

    @Test
    fun aTrackPieceKeepsAMissingAltitudeSample() {
        val text = """{"pieces":[{"lat":[1,2,3],"lng":[4,5,6],"t":[0,1,2],"alt":[100,null,120]}]}"""
        val data = AtJson.decodeFromString(SegmentTrackData.serializer(), text)
        assertEquals(listOf(100, null, 120), data.pieces.single().alt)
        assertEquals(text, AtJson.encodeToString(SegmentTrackData.serializer(), data))
    }

    @Test
    fun leaderboardBracketsRoundTrip() {
        val brackets =
            LeaderboardBracketsRecord(
                updatedAt = Instant.parse("2026-10-22T12:00:00Z"),
                ageGroup = LeaderboardAgeGroup.FROM_35,
                gender = LeaderboardGender.FEMALE,
            )
        val json = AtJson.encodeToJsonElement(LeaderboardBracketsRecord.serializer(), brackets).jsonObject
        assertEquals(Nsid.ACTOR_LEADERBOARD_BRACKETS, json["\$type"]?.jsonPrimitive?.content)
        assertEquals("35-44", json["ageGroup"]?.jsonPrimitive?.content)
        assertFalse("weightClass" in json)
        assertEquals(brackets, AtJson.decodeFromJsonElement(LeaderboardBracketsRecord.serializer(), json))
    }

    @Test
    fun segmentStarRoundTrip() {
        val segment = AtUri.of(Did("did:plc:bob"), Nsid.FEED_SEGMENT, "3l2segment22")
        val star = SegmentStarRecord(subject = StrongRef(segment, Cid("bafysegment")), createdAt = Instant.parse("2026-10-21T12:00:00Z"))
        val json = AtJson.encodeToJsonElement(SegmentStarRecord.serializer(), star).jsonObject
        assertEquals(Nsid.FEED_SEGMENT_STAR, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(segment.value, json["subject"]!!.jsonObject["uri"]?.jsonPrimitive?.content)
        assertEquals(star, AtJson.decodeFromJsonElement(SegmentStarRecord.serializer(), json))
    }

    @Test
    fun aLiftRoundTripsWithItsKind() {
        val lift =
            SegmentRecord(
                name = "Summit Quad",
                sport = SegmentSportGroup.ALPINE,
                line = "_p~iF~ps|U_ulLnnqC",
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
                kind = SegmentKind.LIFT,
            )
        val json = AtJson.encodeToJsonElement(SegmentRecord.serializer(), lift).jsonObject
        assertEquals("lift", json["kind"]?.jsonPrimitive?.content)
        assertEquals(lift, AtJson.decodeFromJsonElement(SegmentRecord.serializer(), json))
    }

    @Test
    fun aOneWaySegmentRoundTripsWithItsFlag() {
        val record =
            SegmentRecord(
                name = "Clarks",
                sport = SegmentSportGroup.RIDE,
                line = "_p~iF~ps|U_ulLnnqC",
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
                oneWay = true,
            )
        val json = AtJson.encodeToJsonElement(SegmentRecord.serializer(), record).jsonObject
        assertEquals("true", json["oneWay"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(SegmentRecord.serializer(), json))
        assertFalse("oneWay" in AtJson.encodeToJsonElement(SegmentRecord.serializer(), record.copy(oneWay = null)).jsonObject)
    }

    @Test
    fun aSegmentsClimbAndAPathsOneWaysRoundTrip() {
        val record =
            SegmentRecord(
                name = "Rush",
                sport = SegmentSportGroup.RIDE,
                line = "_p~iF~ps|U_ulLnnqC",
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
                oneWay = true,
                climb = SegmentClimbs.DOWNHILL,
            )
        val json = AtJson.encodeToJsonElement(SegmentRecord.serializer(), record).jsonObject
        assertEquals("downhill", json["climb"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(SegmentRecord.serializer(), json))
        assertFalse("climb" in AtJson.encodeToJsonElement(SegmentRecord.serializer(), record.copy(climb = null)).jsonObject)
        assertEquals(null, SegmentClimbs.of("sideways"), "an unknown value reads as none")

        val oneWay = PathOneWay(SegmentSportGroup.RIDE, direction = "downhill")
        val encoded = AtJson.encodeToJsonElement(PathOneWay.serializer(), oneWay).jsonObject
        assertEquals("ride", encoded["sport"]?.jsonPrimitive?.content)
        assertEquals(oneWay, AtJson.decodeFromJsonElement(PathOneWay.serializer(), encoded))
    }

    @Test
    fun segmentRoundTrip() {
        val alice = Did("did:plc:alice")
        val activity = AtUri.of(alice, Nsid.FEED_ACTIVITY, "3l2abcdefgh22")
        val record =
            SegmentRecord(
                name = "Hill climb",
                sport = SegmentSportGroup.RIDE,
                line = "_p~iF~ps|U_ulLnnqC",
                source = SegmentSource.ATHLETE,
                license = "CC0-1.0",
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
                derivedFrom = StrongRef(activity, Cid("bafyactivity")),
            )
        val json = AtJson.encodeToJsonElement(SegmentRecord.serializer(), record).jsonObject
        assertEquals(Nsid.FEED_SEGMENT, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(SegmentRecord.serializer(), json))

        val bare =
            AtJson.decodeFromString(
                SegmentRecord.serializer(),
                """{"${'$'}type":"${Nsid.FEED_SEGMENT}","name":"Hill","sport":"ride","line":"_p~iF","source":"osm",""" +
                    """"license":"ODbL-1.0","createdAt":"2026-10-15T12:00:00Z","later":1}""",
            )
        assertNull(bare.derivedFrom)
        assertNull(bare.attribution)
        assertNull(bare.kind)
        assertFalse("kind" in AtJson.encodeToJsonElement(SegmentRecord.serializer(), bare).jsonObject)
        assertFalse("derivedFrom" in AtJson.encodeToJsonElement(SegmentRecord.serializer(), bare).jsonObject)
        assertFalse("attribution" in AtJson.encodeToJsonElement(SegmentRecord.serializer(), bare).jsonObject)

        val agency =
            record.copy(source = SegmentSource.AGENCY, license = "CC0-1.0", derivedFrom = null, attribution = "USDA Forest Service")
        val agencyJson = AtJson.encodeToJsonElement(SegmentRecord.serializer(), agency).jsonObject
        assertEquals("USDA Forest Service", agencyJson["attribution"]?.jsonPrimitive?.content)
        assertEquals(agency, AtJson.decodeFromJsonElement(SegmentRecord.serializer(), agencyJson))

        val uri = AtUri.of(alice, Nsid.FEED_SEGMENT, "3l2abcdefgh44")
        val effort =
            EffortView(
                segment = SegmentViewBasic(uri, name = record.name, sport = record.sport, distanceMeters = 1_200),
                activity = activity,
                startOffset = 120,
                elapsed = 611,
                startedOn = "2026-10-15",
                best = true,
            )
        val view =
            SegmentView(
                uri = uri,
                cid = Cid("bafysegment"),
                creator = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                record = record,
                distanceMeters = 1_200,
                viewer = SegmentViewerState(best = effort),
            )
        val output = GetSegment.Output(view)
        val outputJson = AtJson.encodeToJsonElement(GetSegment.Output.serializer(), output).jsonObject
        assertFalse("eBike" in outputJson["segment"]!!.jsonObject["viewer"]!!.jsonObject["best"]!!.jsonObject)
        assertEquals(output, AtJson.decodeFromJsonElement(GetSegment.Output.serializer(), outputJson))
        assertFalse("status" in outputJson["segment"]!!.jsonObject)
        assertFalse("duplicateOf" in outputJson["segment"]!!.jsonObject)
        assertFalse("elevationProfile" in outputJson)
    }

    @Test
    fun getSegmentProfileRoundTrips() {
        val view =
            SegmentView(
                uri = AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3ks"),
                cid = Cid("bafysegment"),
                creator = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test")),
                record =
                    SegmentRecord(
                        "Hill",
                        sport = "run",
                        line = "_p~iF~ps|U",
                        source = "athlete",
                        license = "CC0-1.0",
                        createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                    ),
                distanceMeters = 1_200,
            )
        val output = GetSegment.Output(view, elevationProfile = ElevationProfile(listOf(14_240, 14_310, 15_670)))
        val json = AtJson.encodeToJsonElement(GetSegment.Output.serializer(), output).jsonObject
        assertEquals(3, json["elevationProfile"]!!.jsonObject["heights"]!!.jsonArray.size)
        assertFalse("maxGrade" in json["elevationProfile"]!!.jsonObject)
        assertEquals(output, AtJson.decodeFromJsonElement(GetSegment.Output.serializer(), json))

        val graded = GetSegment.Output(view, elevationProfile = ElevationProfile(listOf(14_240, 14_310, 15_670), maxGrade = 162))
        val gradedJson = AtJson.encodeToJsonElement(GetSegment.Output.serializer(), graded).jsonObject
        assertEquals(162, gradedJson["elevationProfile"]!!.jsonObject["maxGrade"]!!.jsonPrimitive.int)
        assertEquals(graded, AtJson.decodeFromJsonElement(GetSegment.Output.serializer(), gradedJson))
    }

    @Test
    fun getSegmentGroupRoundTrips() {
        val uri = AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3ks")
        val view =
            SegmentView(
                uri = uri,
                cid = Cid("bafysegment"),
                creator = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test")),
                record =
                    SegmentRecord(
                        "Hill",
                        sport = "run",
                        line = "_p~iF~ps|U",
                        source = "athlete",
                        license = "CC0-1.0",
                        createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                    ),
                distanceMeters = 1_200,
            )
        val alone = AtJson.encodeToJsonElement(GetSegment.Output.serializer(), GetSegment.Output(view)).jsonObject
        assertFalse("group" in alone["segment"]!!.jsonObject)
        assertEquals(0, alone["groupMembers"]?.jsonArray?.size ?: 0, "none, empty or left out")
        assertEquals(uri, view.groupKey, "a segment without a group is alone")

        val root = AtUri("at://did:plc:bob/${Nsid.FEED_SEGMENT}/3kr")
        val member = GetSegment.GroupMember(root, sport = SegmentSportGroup.RIDE, name = "Hill", line = "_p~iF~ps|U")
        val output = GetSegment.Output(view.copy(group = root), groupMembers = listOf(member))
        val json = AtJson.encodeToJsonElement(GetSegment.Output.serializer(), output).jsonObject
        assertEquals(root.value, json["segment"]!!.jsonObject["group"]!!.jsonPrimitive.content)
        assertFalse("kind" in json["groupMembers"]!!.jsonArray.single().jsonObject)
        assertEquals(output, AtJson.decodeFromJsonElement(GetSegment.Output.serializer(), json))
        assertEquals(root, output.segment.groupKey)
    }

    @Test
    fun pathRecordAndViewRoundTrip() {
        val record =
            PathRecord(
                "Ann's",
                kind = PathKind.TRAIL,
                lines = listOf("_p~iF~ps|U", "_ulLnnqC"),
                source = "osm",
                license = "ODbL-1.0",
                createdAt = Instant.parse("2026-11-16T00:00:00Z"),
            )
        val json = AtJson.encodeToJsonElement(PathRecord.serializer(), record).jsonObject
        assertEquals(Nsid.FEED_PATH, json["\$type"]!!.jsonPrimitive.content)
        assertFalse("attribution" in json, "no attribution, left out")
        assertEquals(record, AtJson.decodeFromJsonElement(PathRecord.serializer(), json))
        val credited = record.copy(attribution = "USDA Forest Service")
        assertEquals(credited, AtJson.decodeFromString(PathRecord.serializer(), AtJson.encodeToString(PathRecord.serializer(), credited)))
        assertFalse("sections" in json, "no sections, left out")
        val sectioned = record.copy(sections = listOf(PathSection("Through the Trees Trail", segments = listOf("3kbranch", "3kspan"))))
        val sectionedJson = AtJson.encodeToJsonElement(PathRecord.serializer(), sectioned).jsonObject
        assertEquals("3kspan", sectionedJson["sections"]!!.jsonArray.single().jsonObject["segments"]!!.jsonArray[1].jsonPrimitive.content)
        assertEquals(sectioned, AtJson.decodeFromJsonElement(PathRecord.serializer(), sectionedJson))
    }

    @Test
    fun pathViewRoundTrip() {
        val uri = AtUri("at://did:plc:importer/${Nsid.FEED_PATH}/anns")
        val view =
            PathView(
                uri,
                cid = Cid("bafyanns"),
                kind = PathKind.TRAIL,
                name = "Ann's",
                lines = listOf("_p~iF~ps|U", "_ulLnnqC"),
                lengthMeters = 5_400,
                source = "osm",
                license = "ODbL-1.0",
                sports = listOf("ride"),
                groupCount = 3,
            )
        assertEquals(view, AtJson.decodeFromString(PathView.serializer(), AtJson.encodeToString(PathView.serializer(), view)))
        val segment =
            SegmentView(
                uri = AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3kb"),
                cid = Cid("bafysegment"),
                creator = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test")),
                record =
                    SegmentRecord(
                        "Hill",
                        sport = "run",
                        line = "_p~iF~ps|U",
                        source = "athlete",
                        license = "CC0-1.0",
                        createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                    ),
                distanceMeters = 1_200,
                paths = listOf(uri),
            )
        val encoded = AtJson.encodeToJsonElement(SegmentView.serializer(), segment).jsonObject
        assertEquals(uri.value, encoded["paths"]!!.jsonArray.single().jsonPrimitive.content)
        assertEquals(segment, AtJson.decodeFromJsonElement(SegmentView.serializer(), encoded))

        val bare =
            AtJson.decodeFromString(
                GetPath.Output.serializer(),
                """{"path":${AtJson.encodeToString(PathView.serializer(), view)},"segments":[]}""",
            )
        assertEquals(emptyList(), bare.sections, "an older AppView's output has no sections")
        val output =
            GetPath.Output(
                view,
                segments = listOf(segment),
                sections = listOf(GetPath.SectionView("Through the Trees Trail", segments = listOf(segment.uri))),
            )
        assertEquals(
            output,
            AtJson.decodeFromString(GetPath.Output.serializer(), AtJson.encodeToString(GetPath.Output.serializer(), output)),
        )
    }

    @Test
    fun segmentViewElevationRoundTrips() {
        val alice = Did("did:plc:alice")
        val record =
            SegmentRecord(
                "Hill climb",
                sport = SegmentSportGroup.RIDE,
                line = "_p~iF~ps|U_ulLnnqC",
                source = SegmentSource.ATHLETE,
                license = "CC0-1.0",
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
            )
        val view =
            SegmentView(
                AtUri.of(alice, Nsid.FEED_SEGMENT, "3l2abcdefgh44"),
                cid = Cid("bafysegment"),
                creator = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                record = record,
                distanceMeters = 1_200,
            )
        val bareJson = AtJson.encodeToJsonElement(SegmentView.serializer(), view).jsonObject
        assertFalse("elevationGain" in bareJson)
        assertFalse("elevationLoss" in bareJson)
        assertFalse("elevationSource" in bareJson)

        val climbing = view.copy(elevationGain = 84, elevationLoss = 12, elevationSource = SegmentElevationSource.TERRAIN)
        val climbingJson = AtJson.encodeToJsonElement(SegmentView.serializer(), climbing).jsonObject
        assertEquals(84, climbingJson["elevationGain"]?.jsonPrimitive?.content?.toInt())
        assertEquals(12, climbingJson["elevationLoss"]?.jsonPrimitive?.content?.toInt())
        assertEquals("terrain", climbingJson["elevationSource"]?.jsonPrimitive?.content)
        assertEquals(climbing, AtJson.decodeFromJsonElement(SegmentView.serializer(), climbingJson))
    }

    @Test
    fun statusesAndTheCheckRoundTrip() {
        val alice = Did("did:plc:alice")
        val uri = AtUri.of(alice, Nsid.FEED_SEGMENT, "3l2abcdefgh44")
        val record =
            SegmentRecord(
                "Hill climb",
                sport = SegmentSportGroup.RIDE,
                line = "_p~iF~ps|U_ulLnnqC",
                source = SegmentSource.ATHLETE,
                license = "CC0-1.0",
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
            )
        val view =
            SegmentView(
                uri,
                cid = Cid("bafysegment"),
                creator = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                record = record,
                distanceMeters = 1_200,
            )
        val effort =
            EffortView(
                SegmentViewBasic(uri, name = record.name, sport = record.sport, distanceMeters = 1_200),
                activity = AtUri.of(alice, Nsid.FEED_ACTIVITY, "3l2abcdefgh22"),
                startOffset = 120,
                elapsed = 611,
                startedOn = "2026-10-15",
            )
        assertEquals(SegmentStatus.ACTIVE, SegmentStatus.of(view.status))

        val original = AtUri.of(Did("did:plc:bob"), Nsid.FEED_SEGMENT, "3l2abcdefgh11")
        val duplicate = view.copy(status = SegmentStatus.DUPLICATE, duplicateOf = original, viewer = null)
        val checked = CheckSegment.Output(duplicates = listOf(duplicate), remaining = 8)
        val checkedJson = AtJson.encodeToJsonElement(CheckSegment.Output.serializer(), checked).jsonObject
        val duplicateJson = checkedJson["duplicates"]!!.jsonArray[0].jsonObject
        assertEquals(SegmentStatus.DUPLICATE, duplicateJson["status"]?.jsonPrimitive?.content)
        assertEquals(original.value, duplicateJson["duplicateOf"]?.jsonPrimitive?.content)
        assertEquals(checked, AtJson.decodeFromJsonElement(CheckSegment.Output.serializer(), checkedJson))

        val basic = effort.segment.copy(status = SegmentStatus.PROPOSED)
        assertEquals(
            basic,
            AtJson.decodeFromJsonElement(SegmentViewBasic.serializer(), AtJson.encodeToJsonElement(SegmentViewBasic.serializer(), basic)),
        )
        assertEquals(SegmentStatus.ACTIVE, SegmentStatus.of("someday"))
        assertEquals(SegmentStatus.ARCHIVED, SegmentStatus.of(SegmentStatus.ARCHIVED))

        val input = CheckSegment.Input(sport = SegmentSportGroup.RUN, line = record.line)
        assertEquals(
            input,
            AtJson.decodeFromJsonElement(
                CheckSegment.Input.serializer(),
                AtJson.encodeToJsonElement(CheckSegment.Input.serializer(), input),
            ),
        )
    }

    @Test
    fun leaderboardFieldsRoundTrip() {
        val alice = Did("did:plc:alice")
        val activity = AtUri.of(alice, Nsid.FEED_ACTIVITY, "3l2abcdefgh22")
        val track =
            SegmentTrackRecord(
                activity = activity,
                createdAt = Instant.parse("2026-10-15T12:00:00Z"),
                data = BlobRef(ref = BlobRef.Link("bafkreidata"), mimeType = SegmentTrackRecord.MIME_TYPE, size = 120),
                excludeFromLeaderboards = true,
            )
        val trackJson = AtJson.encodeToJsonElement(SegmentTrackRecord.serializer(), track).jsonObject
        assertEquals("true", trackJson["excludeFromLeaderboards"]?.jsonPrimitive?.content)
        assertEquals(track, AtJson.decodeFromJsonElement(SegmentTrackRecord.serializer(), trackJson))
        val unmarked = track.copy(excludeFromLeaderboards = null)
        assertFalse("excludeFromLeaderboards" in AtJson.encodeToJsonElement(SegmentTrackRecord.serializer(), unmarked).jsonObject)

        val prefs = SegmentPrefsRecord(matching = true, updatedAt = Instant.parse("2026-10-15T12:00:00Z"), hideFromLeaderboards = true)
        val prefsJson = AtJson.encodeToJsonElement(SegmentPrefsRecord.serializer(), prefs).jsonObject
        assertEquals(prefs, AtJson.decodeFromJsonElement(SegmentPrefsRecord.serializer(), prefsJson))
        val old =
            AtJson.decodeFromString(
                SegmentPrefsRecord.serializer(),
                """{"${'$'}type":"${Nsid.ACTOR_SEGMENT_PREFS}","matching":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
            )
        assertNull(old.hideFromLeaderboards)
        assertFalse("hideFromLeaderboards" in AtJson.encodeToJsonElement(SegmentPrefsRecord.serializer(), old).jsonObject)

        val segment = AtUri.of(alice, Nsid.FEED_SEGMENT, "3l2abcdefgh44")
        val effort =
            EffortView(
                SegmentViewBasic(segment, name = "Hill climb", sport = SegmentSportGroup.RIDE, distanceMeters = 1_200),
                activity = activity,
                startOffset = 120,
                elapsed = 611,
                startedOn = "2026-10-15",
                best = true,
                rank = 3,
            )
        val entry = LeaderboardEntry(rank = 3, athlete = ProfileViewBasic(did = alice, handle = Handle("alice.test")), effort = effort)
        val output = GetSegmentLeaderboard.Output(entries = listOf(entry), viewer = entry, cursor = "611::did:plc:alice")
        val outputJson = AtJson.encodeToJsonElement(GetSegmentLeaderboard.Output.serializer(), output).jsonObject
        assertEquals(output, AtJson.decodeFromJsonElement(GetSegmentLeaderboard.Output.serializer(), outputJson))
        assertFalse("notRanked" in outputJson["entries"]!!.jsonArray[0].jsonObject["effort"]!!.jsonObject)
        val unranked = effort.copy(best = null, rank = null, notRanked = NotRanked.IMPLAUSIBLE)
        assertEquals(
            unranked,
            AtJson.decodeFromJsonElement(EffortView.serializer(), AtJson.encodeToJsonElement(EffortView.serializer(), unranked)),
        )
        val bare =
            """{"segment":{"uri":"$segment","name":"Hill","sport":"ride","distanceMeters":1200},"activity":"$activity",""" +
                """"startOffset":1,"elapsed":2,"startedOn":"2026-10-15"}"""
        val old2 = AtJson.decodeFromString(EffortView.serializer(), bare)
        assertNull(old2.rank)
        assertNull(old2.notRanked)
    }

    @Test
    fun leaderboardBoardsRoundTrip() {
        val output = GetSegmentLeaderboard.Output(emptyList(), board = Sport.RIDE, boards = listOf(Sport.RIDE, SegmentBoard.E_BIKE))
        val json = AtJson.encodeToJsonElement(GetSegmentLeaderboard.Output.serializer(), output).jsonObject
        assertEquals("ride", json["board"]?.jsonPrimitive?.content)
        assertEquals(listOf("ride", "eBike"), json["boards"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(output, AtJson.decodeFromJsonElement(GetSegmentLeaderboard.Output.serializer(), json))
    }

    @Test
    fun leaderboardParamsRoundTrip() {
        val segment = AtUri.of(Did("did:plc:alice"), Nsid.FEED_SEGMENT, "3l2abcdefgh44")
        val params =
            GetSegmentLeaderboard.Params(
                segment,
                period = LeaderboardPeriod.MONTH,
                scope = LeaderboardScope.FOLLOWING,
                board = SegmentBoard.E_BIKE,
                ageGroup = LeaderboardAgeGroup.FROM_75,
                gender = LeaderboardGender.NON_BINARY,
                limit = 30,
            )
        val encoded = XrpcParams.encode(GetSegmentLeaderboard.Params.serializer(), params)
        assertTrue(QueryParam("board", "eBike") in encoded)
        assertTrue(QueryParam("ageGroup", "75+") in encoded)
        assertEquals(
            params,
            XrpcParams.decode(GetSegmentLeaderboard.Params.serializer(), encoded.groupBy({ it.name }, { it.value })),
        )
    }

    @Test
    fun nameSearchParamsRoundTrip() {
        val everywhere = SearchSegmentNames.Params(q = "hogback")
        val bare = XrpcParams.encode(SearchSegmentNames.Params.serializer(), everywhere)
        assertEquals(listOf(QueryParam("q", "hogback")), bare)
        val inArea =
            SearchSegmentNames.Params(
                q = "hog",
                minLat = 443_000_000,
                minLng = -728_000_000,
                maxLat = 444_000_000,
                maxLng = -727_000_000,
                nearLat = 443_500_000,
                nearLng = -727_500_000,
                sport = SegmentSportGroup.RIDE,
                limit = 30,
            )
        val encoded = XrpcParams.encode(SearchSegmentNames.Params.serializer(), inArea)
        assertTrue(QueryParam("nearLat", "443500000") in encoded)
        assertEquals(
            inArea,
            XrpcParams.decode(SearchSegmentNames.Params.serializer(), encoded.groupBy({ it.name }, { it.value })),
        )
        val output = AtJson.decodeFromString(SearchSegmentNames.Output.serializer(), """{"segments":[]}""")
        assertEquals(SearchSegmentNames.Output(emptyList()), output)
    }

    @Test
    fun mayorsRoundTrip() {
        val segment = AtUri.of(Did("did:plc:alice"), Nsid.FEED_SEGMENT, "3l2abcdefgh44")
        val params =
            GetSegmentMayors.Params(
                segment,
                period = MayorPeriod.LAST_WEEK,
                scope = LeaderboardScope.FOLLOWING,
                board = Sport.CANOE,
                limit = 1,
            )
        val encoded = XrpcParams.encode(GetSegmentMayors.Params.serializer(), params)
        assertTrue(QueryParam("period", "lastWeek") in encoded)
        assertEquals(params, XrpcParams.decode(GetSegmentMayors.Params.serializer(), encoded.groupBy({ it.name }, { it.value })))

        val alice = Did("did:plc:alice")
        val entry =
            MayorEntry(
                rank = 1,
                athlete = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                efforts = 14,
                reachedOn = "2026-10-18",
            )
        val output =
            GetSegmentMayors.Output(
                entries = listOf(entry),
                viewer = entry,
                cursor = "14::2026-10-18::did:plc:alice",
                board = Sport.CANOE,
                boards = listOf(Sport.KAYAK, Sport.CANOE),
            )
        val json = AtJson.encodeToJsonElement(GetSegmentMayors.Output.serializer(), output).jsonObject
        assertEquals("2026-10-18", json["entries"]!!.jsonArray[0].jsonObject["reachedOn"]?.jsonPrimitive?.content)
        assertEquals(output, AtJson.decodeFromJsonElement(GetSegmentMayors.Output.serializer(), json))
        assertEquals(emptyList(), AtJson.decodeFromString(GetSegmentMayors.Output.serializer(), """{"entries":[]}""").boards)
    }
}
