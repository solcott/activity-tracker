package io.github.solcott.activitytracker.data.goals

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GoalClub
import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPause
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.PauseNoteRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentChoice
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.clubGoal
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * The athlete's goals (goals/goal-records, goals/goal-pauses): written through the outbox where their visibility says, read from the
 * AppView.
 */
class GoalRepositoryTest {
    private val pds = FakeAthletePds()
    private val created = Instant.parse("2026-11-01T12:00:00Z")
    private val weekly =
        GoalRecord(
            kind = GoalKind.VOLUME,
            createdAt = created,
            name = "Run 40 km a week",
            sports = listOf("run"),
            measure = GoalMeasure.DISTANCE,
            every = GoalEvery.WEEK,
            start = "2026-11-02",
            targets = listOf(GoalTarget(from = "2026-11-02", value = 40_000)),
        )
    private val rkey = "3kweekly"
    private val uri = AtUri("at://${pds.did.value}/${Nsid.GOAL_GOAL}/$rkey")

    private lateinit var session: FakeAthletePds.Session

    private suspend fun goals(): GoalRepository {
        session = pds.session()
        return GoalRepository(session.clients, Clock.System, session.goalSaves)
    }

    /** Sends every queued write, asserting none is left. */
    private suspend fun send() = assertEquals(0, session.outbox.drain())

    private fun store(place: String, record: GoalRecord = weekly) {
        pds.stored.getOrPut(place) { mutableMapOf() }["${Nsid.GOAL_GOAL}/$rkey"] =
            AtJson.encodeToJsonElement(GoalRecord.serializer(), record) as JsonObject
    }

    private fun storedAt(place: String): GoalRecord? =
        pds.stored[place]?.get("${Nsid.GOAL_GOAL}/$rkey")?.let { AtJson.decodeFromJsonElement(GoalRecord.serializer(), it) }

    private fun view(visibility: String, record: GoalRecord = weekly) =
        GoalView(uri = uri, cid = Cid("bafygoal"), record = record, state = GoalState.ACTIVE, visibility = visibility)

    /** The AppView serves [views] for any `getGoals`. */
    private fun serve(vararg views: GoalView) {
        pds.appViewAnswers[GetGoals.NSID] = AtJson.encodeToString(GetGoals.Output.serializer(), GetGoals.Output(views.toList()))
    }

    @Test
    fun aNewGoalStartsInOnlyMe() = runTest {
        val added = goals().add(weekly)
        send()

        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.GOAL_GOAL, added.rkey!!))
    }

    @Test
    fun aPublicGoalGoesInTheRepo() = runTest {
        val added = goals().add(weekly, Visibility.PUBLIC)
        send()

        assertEquals(setOf(pds.repo), pds.placesOf(Nsid.GOAL_GOAL, added.rkey!!))
    }

    @Test
    fun widenToFollowersMovesUnderTheSameRkey() = runTest {
        store(Visibility.SELF)
        goals().setVisibility(view(Visibility.SELF), Visibility.FOLLOWERS)
        send()

        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.GOAL_GOAL, rkey))
        assertEquals(weekly, storedAt(Visibility.FOLLOWERS))
    }

    @Test
    fun aMoveWhoseDeleteFailsLeavesItAtTheNarrowerThenFinishes() = runTest {
        store(Visibility.SELF)
        val repository = goals()
        repository.setVisibility(view(Visibility.SELF), Visibility.PUBLIC)
        pds.failSpaceDeletes = true

        assertEquals(1, session.outbox.drain())
        // Written to its new place, still in Only me: never readable wider than the narrower copy says until the move ends.
        assertEquals(setOf(pds.repo, Visibility.SELF), pds.placesOf(Nsid.GOAL_GOAL, rkey))

        pds.failSpaceDeletes = false
        send()
        assertEquals(setOf(pds.repo), pds.placesOf(Nsid.GOAL_GOAL, rkey))
    }

    @Test
    fun aSkipIsAppliedToTheGoalAsStored() = runTest {
        // Another device paused it meanwhile: the skip keeps that pause.
        store(Visibility.SELF, weekly.copy(pauses = listOf(GoalPause(from = "2026-12-20"))))
        goals().skip(view(Visibility.SELF), period = LocalDate(2026, 12, 7))
        send()

        val stored = storedAt(Visibility.SELF)!!
        assertEquals(listOf("2026-12-07"), stored.skips)
        assertEquals(listOf(GoalPause(from = "2026-12-20")), stored.pauses)
    }

    @Test
    fun sayWhenMetTurnsOnAndOffOnTheGoalAsStored() = runTest {
        // A newer client added a field: turning the switch keeps it.
        val withExtra = weekly.copy(unknownFields = JsonObject(mapOf("colour" to JsonPrimitive("teal"))))
        store(Visibility.FOLLOWERS, withExtra)
        val repository = goals()
        repository.setSayWhenMet(view(Visibility.FOLLOWERS), on = true)
        send()
        assertEquals(withExtra.copy(sayWhenMet = true), storedAt(Visibility.FOLLOWERS))
        assertEquals(JsonPrimitive("teal"), pds.stored.getValue(Visibility.FOLLOWERS).getValue("${Nsid.GOAL_GOAL}/$rkey")["colour"])

        repository.setSayWhenMet(view(Visibility.FOLLOWERS), on = false)
        send()
        assertNull(storedAt(Visibility.FOLLOWERS)!!.sayWhenMet, "off writes nothing")
        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.GOAL_GOAL, rkey))
    }

    private val segment = StrongRef(AtUri("at://did:plc:carol/${Nsid.FEED_SEGMENT}/3ks"), cid = Cid("bafysegx"))

    private fun mark(subject: String, target: Int, segment: StrongRef? = null, distance: Int? = null) =
        GoalRecord(
            kind = GoalKind.MARK,
            createdAt = created,
            name = "A mark",
            mark = GoalMark(subject, segment = segment, distance = distance),
            start = "2026-11-02",
            end = "2027-01-31",
            targets = listOf(GoalTarget(from = "2026-11-02", value = target)),
        )

    @Test
    fun eachMarkSubjectIsSavedAsWritten() = runTest {
        val repository = goals()
        val records =
            listOf(
                mark(MarkSubject.SEGMENT_TIME, 245, segment = segment),
                mark(MarkSubject.FTP, 260),
                mark(MarkSubject.DISTANCE_TIME, 1_290, distance = 5_000),
            )
        val added = records.map { repository.add(it) }
        send()
        records.zip(added).forEach { (record, uri) ->
            val stored = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GOAL_GOAL}/${uri.rkey}")
            assertEquals(record, AtJson.decodeFromJsonElement(GoalRecord.serializer(), stored))
        }
    }

    @Test
    fun editingAMarkKeepsWhatANewerClientAdded() = runTest {
        val newer =
            AtJson.decodeFromString(
                GoalRecord.serializer(),
                """{"${'$'}type":"${Nsid.GOAL_GOAL}","kind":"mark","mark":{"subject":"vo2max","window":"30d"},""" +
                    """"start":"2026-11-02","targets":[{"from":"2026-11-02","value":55}],"createdAt":"2026-11-01T12:00:00Z"}""",
            )
        store(Visibility.SELF, newer)
        goals().edit(view(Visibility.SELF, newer), newer.copy(name = "Lungs"))
        send()
        val stored = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GOAL_GOAL}/$rkey").jsonObject
        assertEquals(JsonPrimitive("Lungs"), stored["name"])
        assertEquals(JsonPrimitive("vo2max"), stored.getValue("mark").jsonObject["subject"])
        assertEquals(JsonPrimitive("30d"), stored["mark"]!!.jsonObject["window"])
    }

    @Test
    fun anEditFromTheFormKeepsFieldsAnotherVersionWrote() = runTest {
        // data/outbox: the form builds the goal whole, so the stored record's unknown fields are carried onto it when sent.
        store(Visibility.SELF)
        val stored = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GOAL_GOAL}/$rkey")
        pds.stored.getValue(Visibility.SELF)["${Nsid.GOAL_GOAL}/$rkey"] = JsonObject(stored + ("future" to JsonPrimitive("kept")))
        goals().edit(view(Visibility.SELF), weekly.copy(name = "Run 50 km a week"))
        send()
        val sent = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GOAL_GOAL}/$rkey").jsonObject
        assertEquals(JsonPrimitive("Run 50 km a week"), sent["name"])
        assertEquals(JsonPrimitive("kept"), sent["future"])
    }

    @Test
    fun theMarkPreviewAsksForTheSubjectAndSegment() = runTest {
        pds.appViewAnswers[GetMarkPreview.NSID] =
            AtJson.encodeToString(
                GetMarkPreview.Output.serializer(),
                GetMarkPreview.Output(listOf(SegmentChoice(segment.uri, cid = segment.cid, name = "Hill")), best = 251),
            )
        val preview = goals().markPreview(MarkSubject.SEGMENT_TIME, segment = segment.uri)
        assertEquals(251, preview.best)
        assertEquals(listOf("Hill"), preview.segments.map { it.name })
        val asked = pds.appViewAsked.single()
        assertTrue("subject=segmentTime" in asked && "segment=" in asked, asked)
    }

    @Test
    fun anEditedGoalKeepsItsSwitch() = runTest {
        store(Visibility.SELF)
        goals().edit(view(Visibility.SELF), weekly.copy(name = "Run more", sayWhenMet = true))
        send()
        assertEquals(true, storedAt(Visibility.SELF)!!.sayWhenMet)
    }

    @Test
    fun pausingSeveralGoalsWritesTheNoteToSelfAndSkipsEvents() = runTest {
        store(Visibility.FOLLOWERS)
        val race =
            GoalRecord(kind = GoalKind.EVENT, createdAt = created, name = "Salt Lake Marathon", event = GoalEvent(date = "2027-05-03"))
        val raceView =
            GoalView(
                uri = AtUri("at://${pds.did.value}/${Nsid.GOAL_GOAL}/3krace"),
                cid = Cid("bxxxxxxx"),
                record = race,
                state = GoalState.ACTIVE,
            )
        goals().pause(listOf(view(Visibility.FOLLOWERS), raceView), LocalDate(2026, 12, 10), LocalDate(2027, 1, 4), " Shoulder ")
        send()

        assertEquals(listOf(GoalPause(from = "2026-12-10", until = "2027-01-04")), storedAt(Visibility.FOLLOWERS)!!.pauses)
        val note = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GOAL_PAUSE_NOTE}/$rkey")
        assertEquals("Shoulder", AtJson.decodeFromJsonElement(PauseNoteRecord.serializer(), note).note)
        // The note is never stored where the goal is.
        assertTrue(pds.stored.getValue(Visibility.FOLLOWERS).keys.none { it.startsWith(Nsid.GOAL_PAUSE_NOTE) })
        assertTrue(pds.placesOf(Nsid.GOAL_GOAL, "3krace").isEmpty())
    }

    @Test
    fun resumingDropsTheNote() = runTest {
        store(Visibility.SELF, weekly.copy(pauses = listOf(GoalPause(from = "2026-12-01"))))
        val repository = goals()
        repository.pause(listOf(view(Visibility.SELF)), LocalDate(2026, 12, 1), note = "Shoulder")
        send()
        repository.resume(view(Visibility.SELF), LocalDate(2026, 12, 10))
        send()

        assertEquals(listOf(GoalPause(from = "2026-12-01", until = "2026-12-10")), storedAt(Visibility.SELF)!!.pauses)
        assertNull(pds.stored.getValue(Visibility.SELF)["${Nsid.GOAL_PAUSE_NOTE}/$rkey"])
    }

    @Test
    fun deleteRemovesTheGoalAndItsNote() = runTest {
        store(pds.repo)
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }["${Nsid.GOAL_PAUSE_NOTE}/$rkey"] =
            AtJson.encodeToJsonElement(PauseNoteRecord.serializer(), PauseNoteRecord(note = "x", from = "2026-12-01", createdAt = created))
                as JsonObject
        goals().delete(view(Visibility.PUBLIC))
        send()

        assertTrue(pds.placesOf(Nsid.GOAL_GOAL, rkey).isEmpty())
        assertTrue(pds.placesOf(Nsid.GOAL_PAUSE_NOTE, rkey).isEmpty())
    }

    @Test
    fun ownReadsShowQueuedChangesUntilSent() = runTest {
        serve(view(Visibility.SELF))
        val repository = goals()
        repository.end(view(Visibility.SELF))
        val added = repository.add(weekly.copy(name = "Ride 600 km in December"), Visibility.FOLLOWERS)

        val shown = repository.goals(pds.did.value, includeEnded = true)
        assertEquals(listOf(added, uri), shown.map { it.uri })
        assertEquals(GoalState.ENDED, shown.last().state)
        assertEquals(Visibility.FOLLOWERS, shown.first().visibility)
        // Without ended ones, the ended goal leaves the list at once.
        assertEquals(listOf(added), repository.goals(pds.did.value).map { it.uri })
    }

    @Test
    fun someoneElsesGoalsAreAsServed() = runTest {
        val repository = goals()
        repository.delete(view(Visibility.SELF))
        serve(view(Visibility.FOLLOWERS))

        assertEquals(1, repository.goals("did:plc:bob").size)
    }

    private val clubGoalUri = AtUri.of(Did("did:plc:club"), Nsid.CLUB_GOAL, "3kgdec")

    private fun clubGoal(joinedGoal: AtUri? = null) =
        ClubGoalView(
            uri = clubGoalUri,
            cid = Cid("bafyclubgoal"),
            club =
                ClubViewBasic(
                    did = Did("did:plc:club"),
                    handle = Handle("lonepeak.clubs.test"),
                    displayName = "Lone Peak Riders",
                    sports = listOf("ride"),
                    kind = ClubKind.CLUB,
                    joinPolicy = JoinPolicy.INVITE,
                    visibility = ClubVisibility.PUBLIC,
                    memberCount = 3,
                    access = ClubAccess.FULL,
                ),
            record =
                ClubGoalRecord(
                    "10,000 km in December",
                    measure = ClubGoalMeasure.DISTANCE,
                    target = 10_000_000,
                    start = "2026-12-01",
                    end = "2026-12-31",
                    createdAt = created,
                ),
            status = ClubGoalStatus.IN_PROGRESS,
            period = GoalPeriodView("2026-12-01", end = "2026-12-31", target = 10_000_000, value = 0, outcome = GoalOutcome.IN_PROGRESS),
            viewer = ClubGoalViewerState(listed = true, joinedGoal = joinedGoal),
        )

    @Test
    fun joiningFromTheClubPageSavesAnOnlyMeClubGoal() = runTest {
        serve()
        val joined = goals().join(clubGoal())
        send()

        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.GOAL_GOAL, joined.rkey!!))
        val record =
            AtJson.decodeFromJsonElement(
                GoalRecord.serializer(),
                pds.stored.getValue(Visibility.SELF).getValue("${Nsid.GOAL_GOAL}/${joined.rkey}"),
            )
        assertEquals(GoalKind.CLUB, record.kind)
        assertEquals(clubGoalUri, record.clubGoal)
    }

    @Test
    fun aJoinedGoalIsNeverStoredPublic() = runTest {
        serve()
        // It names the club's goal, which may be a members-only club's, and every repo record is read by anyone.
        assertFailsWith<IllegalArgumentException> { goals().join(clubGoal(), visibility = Visibility.PUBLIC) }
        goals().join(clubGoal(), visibility = Visibility.FOLLOWERS)
    }

    @Test
    fun aSecondJoinIsRefusedWhileTheFirstIsQueuedOrSaved() = runTest {
        serve()
        val repository = goals()
        val first = repository.join(clubGoal())
        // Still queued: the overlay knows it.
        assertFailsWith<AlreadyJoinedException> { repository.join(clubGoal()) }
        send()
        // Saved, as the AppView tells it.
        assertFailsWith<AlreadyJoinedException> { repository.join(clubGoal(joinedGoal = first)) }
    }

    @Test
    fun leavingDeletesTheJoinedGoal() = runTest {
        val record =
            GoalRecord(kind = GoalKind.CLUB, createdAt = created, club = GoalClub(goal = StrongRef(clubGoalUri, Cid("bafyclubgoal"))))
        store(Visibility.SELF, record)
        serve(view(Visibility.SELF, record))

        goals().leave(clubGoalUri, joinedGoal = uri)
        send()

        assertNull(storedAt(Visibility.SELF))
    }
}
