package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.CLUB_LABEL_REASON_KEY
import io.github.solcott.activitytracker.lexicon.atgrp.ALL
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A club's own moderation at its host (clubs/club-moderation): reports, the review's answers, bans and appeals. */
class ClubModerationRepositoryTest : ClubRepositoryFixture() {
    private val discussion = "at:space/${club.value}/${Nsid.SPACE_CLUB_DISCUSSION}/self"
    private val thread = "$discussion/did:plc:dave/${Nsid.CLUB_THREAD}/3ksell"
    private val dave = Did("did:plc:dave")

    init {
        hostAnswers[Nsid.ATGRP_MOD_UPDATE_SUBJECT] = subjectView(thread).replace("\"open\"", "\"resolved\"")
        hostAnswers[Nsid.ATGRP_MOD_SUBMIT_REPORT] = """{"eventId":"7","createdAt":"2026-12-02T10:00:00Z"}"""
    }

    /** A moderation repository over a [repository] that created the club, so the athlete holds a session as it. */
    private suspend fun moderation(asClub: Boolean = true): ClubModerationRepository {
        val clubs = repository()
        if (asClub) clubs.create("https://host.test", draft)
        calls.clear()
        return ClubModerationRepository(test.clients, sessions, clubs, Clock.System)
    }

    private fun subjectView(subject: String, count: Int = 1) =
        """{"subject":"$subject","status":"open","createdAt":"2026-12-01T10:00:00Z","updatedAt":"2026-12-01T10:00:00Z",""" +
            """"reportCount":$count}"""

    private fun bodies(method: String): List<JsonObject> =
        calls.filter { it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    private fun labelPuts(): List<JsonObject> = bodies("com.atproto.space.putRecord").filter { it.str("collection") == Nsid.LABEL_RECORD }

    private fun resolved(): JsonObject = bodies(Nsid.ATGRP_MOD_UPDATE_SUBJECT).single()

    @Test
    fun keepResolvesTheReportWithNoLabel() = runTest {
        moderation().answer(club, thread, dave, ReviewAnswer.KEEP)
        assertEquals(emptyList(), labelPuts())
        assertEquals("host.test", calls.single { it.second == Nsid.ATGRP_MOD_UPDATE_SUBJECT }.first)
        assertEquals(thread, resolved().str("subject"))
        assertEquals("resolved", resolved().str("status"))
        assertEquals("keep", resolved().str("note"))
    }

    @Test
    fun hideLabelsTheSubjectInItsOwnSpaceAsTheClubThenResolves() = runTest {
        moderation().answer(club, thread, dave, ReviewAnswer.HIDE)
        val put = labelPuts().single()
        assertEquals(discussion, put.str("space"))
        assertEquals(club.value, put.str("repo"))
        val record = put.getValue("record").jsonObject
        assertEquals(thread, record.str("uri"))
        assertEquals(LabelValue.HIDE, record.str("val"))
        assertEquals("hide", resolved().str("note"))
        val labelled = calls.indexOfFirst { it.second == "com.atproto.space.putRecord" }
        assertTrue(labelled < calls.indexOfFirst { it.second == Nsid.ATGRP_MOD_UPDATE_SUBJECT }, "labelled before it's resolved")
    }

    @Test
    fun takeDownLabelsItAndNamesTheRuleInTheResolution() = runTest {
        moderation().answer(club, thread, dave, ReviewAnswer.TAKE_DOWN, rule = "No selling")
        assertEquals(LabelValue.TAKEDOWN, labelPuts().single().getValue("record").jsonObject.str("val"))
        assertEquals("take_down; rule: No selling", resolved().str("note"))
    }

    @Test
    fun theLabelCarriesTheReasonAndRuleForTheAuthorsNotice() = runTest {
        moderation().answer(club, thread, dave, ReviewAnswer.TAKE_DOWN, rule = "No selling", reasonType = ModReasonType.SPAM)
        val reason = labelPuts().single().getValue("record").jsonObject.getValue(CLUB_LABEL_REASON_KEY).jsonObject
        assertEquals(ModReasonType.SPAM, reason.str("reasonType"))
        assertEquals("No selling", reason.str("rule"))
    }

    @Test
    fun aLabelWithNeitherReasonNorRuleCarriesNoReason() = runTest {
        moderation().answer(club, thread, dave, ReviewAnswer.HIDE)
        assertTrue(CLUB_LABEL_REASON_KEY !in labelPuts().single().getValue("record").jsonObject)
    }

    @Test
    fun aSessionFromBeforeModerationLabelsNothingAndResolvesNothing() = runTest {
        provisionScope = AppScopes.CLUB_SCOPE.split(' ').filterNot { Nsid.LABEL_RECORD in it }.joinToString(" ")
        val moderation = moderation()
        assertFailsWith<ClubModerationScopeMissingException> { moderation.answer(club, thread, dave, ReviewAnswer.TAKE_DOWN) }
        assertEquals(emptyList(), labelPuts())
        assertTrue(calls.none { it.second == Nsid.ATGRP_MOD_UPDATE_SUBJECT })
    }

    @Test
    fun removeDeletesTheAuthorsMembership() = runTest {
        moderation().answer(club, thread, dave, ReviewAnswer.REMOVE)
        val delete = bodies("com.atproto.space.deleteRecord").single()
        assertEquals(Nsid.ATGRP_MEMBERSHIP, delete.str("collection"))
        assertEquals(dave.value, delete.str("rkey"))
        assertEquals(emptyList(), labelPuts())
        assertEquals("remove", resolved().str("note"))
    }

    private fun labelEvent(id: Int, rkey: String, value: String, deleted: Boolean = false, by: Did = club) =
        """{"eventId":"$id","createdAt":"2026-12-0${id}T10:00:00Z","subject":"$thread","event":{"${'$'}type":""" +
            """"org.atgrp.mod.defs#labelEvent","uri":"$discussion/${by.value}/${Nsid.LABEL_RECORD}/$rkey","val":"$value",""" +
            """"deleted":$deleted}}"""

    @Test
    fun reverseDeletesTheClubsLiveLabelsAsTheClubThenResolves() = runTest {
        hostAnswers[Nsid.ATGRP_MOD_QUERY_SUBJECT_HISTORY] =
            """{"events":[${labelEvent(1, "3khide", LabelValue.HIDE)},${labelEvent(2, "3khide", LabelValue.HIDE, deleted = true)},""" +
                """${labelEvent(3, "3ktake", LabelValue.TAKEDOWN)},${labelEvent(4, "3kown", LabelValue.TAKEDOWN, by = dave)}]}"""
        moderation().answer(club, thread, dave, ReviewAnswer.REVERSE)
        val delete = bodies("com.atproto.space.deleteRecord").single()
        assertEquals(discussion, delete.str("space"))
        assertEquals(club.value, delete.str("repo"))
        assertEquals(Nsid.LABEL_RECORD, delete.str("collection"))
        assertEquals("3ktake", delete.str("rkey"))
        assertEquals(emptyList(), labelPuts())
        assertEquals("reverse", resolved().str("note"))
        val deleted = calls.indexOfFirst { it.second == "com.atproto.space.deleteRecord" }
        assertTrue(deleted < calls.indexOfFirst { it.second == Nsid.ATGRP_MOD_UPDATE_SUBJECT }, "deleted before it's resolved")
    }

    @Test
    fun reverseWithNoLiveLabelOnlyResolves() = runTest {
        hostAnswers[Nsid.ATGRP_MOD_QUERY_SUBJECT_HISTORY] =
            """{"events":[${labelEvent(1, "3ktake", LabelValue.TAKEDOWN)},${labelEvent(2, "3ktake", LabelValue.TAKEDOWN, deleted = true)}]}"""
        moderation().answer(club, thread, dave, ReviewAnswer.REVERSE)
        assertEquals(emptyList(), bodies("com.atproto.space.deleteRecord"))
        assertEquals("reverse", resolved().str("note"))
    }

    @Test
    fun reverseFromASessionBeforeModerationDeletesNothingAndResolvesNothing() = runTest {
        hostAnswers[Nsid.ATGRP_MOD_QUERY_SUBJECT_HISTORY] = """{"events":[${labelEvent(1, "3ktake", LabelValue.TAKEDOWN)}]}"""
        provisionScope = AppScopes.CLUB_SCOPE.split(' ').filterNot { Nsid.LABEL_RECORD in it }.joinToString(" ")
        val moderation = moderation()
        assertFailsWith<ClubModerationScopeMissingException> { moderation.answer(club, thread, dave, ReviewAnswer.REVERSE) }
        assertEquals(emptyList(), bodies("com.atproto.space.deleteRecord"))
        assertTrue(calls.none { it.second == Nsid.ATGRP_MOD_UPDATE_SUBJECT })
    }

    @Test
    fun banPutsTheMemberOutThenLabelsTheAccount() = runTest {
        moderation().answer(club, dave.value, dave, ReviewAnswer.BAN)
        val removed = bodies("com.atproto.space.deleteRecord").single()
        val members = "at:space/${club.value}/${Nsid.ATGRP_MEMBERS}/self"
        assertEquals(listOf(members, Nsid.ATGRP_MEMBERSHIP, dave.value), listOf("space", "collection", "rkey").map { removed.str(it) })
        val label = labelPuts().single()
        assertEquals(members, label.str("space"), "an account's label is in the members space")
        assertEquals(dave.value, label.getValue("record").jsonObject.str("uri"))
        assertEquals(ClubModerationRepository.BANNED, label.getValue("record").jsonObject.str("val"))
        val written = calls.map { it.second }.filter { it == "com.atproto.space.deleteRecord" || it == "com.atproto.space.putRecord" }
        assertEquals(listOf("com.atproto.space.deleteRecord", "com.atproto.space.putRecord"), written, "nothing else, in this order")
        assertEquals("ban", resolved().str("note"))
    }

    @Test
    fun someoneTheHostWontPutOutIsNotLabeledAndTheReportStaysOpen() = runTest {
        val moderation = moderation()
        // What the group host answers a moderator putting out an admin.
        failingWith["com.atproto.space.deleteRecord" to Nsid.ATGRP_MEMBERSHIP] = "NotAssignable"
        assertFailsWith<XrpcException> { moderation.answer(club, dave.value, dave, ReviewAnswer.BAN) }
        assertEquals(emptyList(), labelPuts())
        assertTrue(calls.none { it.second == Nsid.ATGRP_MOD_UPDATE_SUBJECT })
    }

    @Test
    fun aBanThatFailedAtTheLabelIsFinishedByAnsweringAgain() = runTest {
        val moderation = moderation()
        failing += "com.atproto.space.putRecord" to Nsid.LABEL_RECORD
        assertFailsWith<Exception> { moderation.answer(club, dave.value, dave, ReviewAnswer.BAN) }
        assertTrue(calls.none { it.second == Nsid.ATGRP_MOD_UPDATE_SUBJECT }, "still open, so it can be answered again")
        failing.clear()
        calls.clear()
        moderation.answer(club, dave.value, dave, ReviewAnswer.BAN)
        assertEquals(dave.value, labelPuts().single().getValue("record").jsonObject.str("uri"))
        assertEquals("ban", resolved().str("note"))
    }

    @Test
    fun openReportsAreReadOldestFirstAsTheClub() = runTest {
        hostAnswers[Nsid.ATGRP_MOD_QUERY_SUBJECTS] = """{"subjects":[${subjectView(thread, 3)},${subjectView(dave.value)}]}"""
        val open = moderation().openReports(club)
        assertEquals(listOf(thread, dave.value), open.map { it.subject })
        assertEquals(3, open.first().reportCount)
        val query = calls.single { it.second == Nsid.ATGRP_MOD_QUERY_SUBJECTS }
        assertEquals("host.test", query.first)
        assertTrue("status=open" in query.third && "sort=oldest" in query.third, query.third)
    }

    @Test
    fun waitingCountsEachHeldClubWithOpenReportsAndLeavesOutTheRest() = runTest {
        hostAnswers[Nsid.ATGRP_MOD_QUERY_SUBJECTS] = """{"subjects":[${subjectView(thread)},${subjectView(dave.value)}]}"""
        assertEquals(listOf(ClubReportsWaiting(club, 2)), moderation().waiting())

        hostAnswers[Nsid.ATGRP_MOD_QUERY_SUBJECTS] = """{"subjects":[]}"""
        assertEquals(emptyList(), moderation().waiting())
    }

    @Test
    fun waitingIsEmptyWithoutASessionAsAnyClubAndFailsWhenEveryClubFails() = runTest {
        assertEquals(emptyList(), moderation(asClub = false).waiting())
        val moderation = moderation()
        failingWith[Nsid.ATGRP_MOD_QUERY_SUBJECTS to ""] = "InternalServerError"
        assertFailsWith<Exception> { moderation.waiting() }
    }

    @Test
    fun canReviewFollowsTheHeldSession() = runTest {
        assertFalse(moderation(asClub = false).canReview(club))
        assertTrue(moderation().canReview(club))
    }

    @Test
    fun historyAsksForTheSubjectOldestFirst() = runTest {
        hostAnswers[Nsid.ATGRP_MOD_QUERY_SUBJECT_HISTORY] =
            """{"events":[{"eventId":"1","createdAt":"2026-12-01T10:00:00Z","subject":"$thread",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#reportEvent","reasonType":"${ModReasonType.SPAM}"}}]}"""
        val history = moderation().history(club, thread)
        assertEquals(1, history.events.size)
        assertNull(history.record)
        val query = calls.single { it.second == Nsid.ATGRP_MOD_QUERY_SUBJECT_HISTORY }.third
        assertTrue("sort=oldest" in query, query)
    }

    @Test
    fun reasonsAreEveryKnownOneWhenTheLabelerCantBeRead() = runTest {
        assertEquals(ModReasonType.ALL, moderation(asClub = false).reasons(club))
    }

    @Test
    fun aReportGoesToTheClubsHostWithTheAthletesServiceAuth() = runTest {
        moderation(asClub = false)
            .report(club, thread, ModReasonType.VIOLATION, reason = "  third sale post  ", cid = "bafyxxxx", rule = "r2")
        val call = calls.single { it.second == Nsid.ATGRP_MOD_SUBMIT_REPORT }
        assertEquals("host.test", call.first)
        val input = AtJson.parseToJsonElement(call.third).jsonObject
        assertEquals(club.value, input.str("group"))
        assertEquals(thread, input.str("subject"))
        assertEquals(ModReasonType.VIOLATION, input.str("reasonType"))
        assertEquals("third sale post", input.str("reason"))
        assertEquals("r2", input.str("rule"))
        assertTrue(calls.any { it.first == "pds.test" && it.second == "com.atproto.server.getServiceAuth" }, "minted by the athlete's PDS")
    }

    @Test
    fun aBlankReportReasonIsLeftOut() = runTest {
        moderation(asClub = false).report(club, thread, ModReasonType.SPAM, reason = "   ")
        assertNull(bodies(Nsid.ATGRP_MOD_SUBMIT_REPORT).single()["reason"])
    }

    @Test
    fun anAppealAndTheAuthorsHistoryGoToTheHostAsTheAthlete() = runTest {
        hostAnswers[Nsid.ATGRP_MOD_SUBMIT_APPEAL] = """{"eventId":"9","createdAt":"2026-12-02T10:00:00Z"}"""
        hostAnswers[Nsid.ATGRP_MOD_QUERY_SELF_HISTORY] =
            """{"events":[{"eventId":"2","createdAt":"2026-12-01T11:00:00Z","subject":"$thread",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#labelEvent","uri":"at:space/x","val":"!takedown"}}]}"""
        val moderation = moderation(asClub = false)
        moderation.appeal(club, thread, note = " It was a joke ")
        val appeal = bodies(Nsid.ATGRP_MOD_SUBMIT_APPEAL).single()
        assertEquals(thread, appeal.str("subject"))
        assertEquals("It was a joke", appeal.str("note"))
        assertEquals(1, moderation.selfHistory(club, thread).size)
        assertTrue(calls.single { it.second == Nsid.ATGRP_MOD_QUERY_SELF_HISTORY }.third.contains("group=did"))
    }

    @Test
    fun subjectsMapBetweenTheHostsSpaceUrisAndTheAppViewsRepoUris() {
        val uri = AtUri.of(dave, Nsid.CLUB_THREAD, "3ksell")
        assertEquals(thread, ClubModerationRepository.discussionSubject(club, uri))
        assertEquals(uri, ClubModerationRepository.appViewUri(thread))
        assertNull(ClubModerationRepository.appViewUri(dave.value))
        assertEquals(dave, ClubModerationRepository.authorOf(thread))
        assertEquals(dave, ClubModerationRepository.authorOf(dave.value))
        assertEquals("at:space/${club.value}/${Nsid.ATGRP_MEMBERS}/self", ClubModerationRepository.spaceOfSubject(club, dave.value).value)
        assertEquals(discussion, ClubModerationRepository.spaceOfSubject(club, thread).value)
        assertEquals(
            "at:space/${club.value}/${Nsid.SPACE_CLUB_EVENTS}/self/${dave.value}/${Nsid.CALENDAR_EVENT}/3kev",
            ClubModerationRepository.eventSubject(club, AtUri.of(dave, Nsid.CALENDAR_EVENT, "3kev")),
        )
    }
}
