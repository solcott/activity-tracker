package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.activity.CombineCue
import io.github.solcott.activitytracker.data.activity.ExportFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

/** The activity page's words and the owner's menu, which both UIs ask (dev/shared-display-text). */
class ActivityPageTextsTest {
    private val manage = ActivityManage(otherRecordings = 0, canUngroup = true, members = 1, canCombine = true, busy = false, error = null)
    private val typedDive = ActivityExportState(persistentListOf(ExportFormat.FIT, ExportFormat.UDDF), summaryOnly = true)

    @Test
    fun aVisibilityChangeWaitingToUploadIsTheFirstNotice() {
        val page = ActivityDetailSamples.page
        assertEquals(emptyList(), ActivityPageTexts.notices(page))
        assertEquals(
            listOf(AppText.named("visibility_change_waiting"), AppText.named("detail_zone_added")),
            ActivityPageTexts.notices(page.copy(visibilityWaiting = true, zoneAdded = true)),
        )
    }

    @Test
    fun theOwnersMenuListsWhatTheActivityAllows() {
        val page =
            ActivityDetailSamples.page.copy(
                isOwn = true,
                manage = manage,
                canHideRouteEnds = true,
                canTrim = true,
                export = ActivityExportState(persistentListOf(ExportFormat.GPX)),
            )
        assertEquals(
            listOf(
                ActivityMenuAction.Edit,
                ActivityMenuAction.Combine,
                ActivityMenuAction.AddRecording,
                ActivityMenuAction.Split,
                ActivityMenuAction.Ungroup,
                ActivityMenuAction.HideStart,
                ActivityMenuAction.HideEnd,
                ActivityMenuAction.Trim,
                ActivityMenuAction.Export,
                ActivityMenuAction.Delete,
            ),
            ActivityPageTexts.ownerMenu(page).map { it.action },
        )
        // Split, Export and Delete are asked about first.
        assertTrue(ActivityPageTexts.ownerMenu(page).filter { it.event() == null }.all { it.action in ASKED })
        assertTrue(ActivityPageTexts.ownerMenu(ActivityDetailSamples.page).isEmpty())
        // A combined activity, a member, a dive or sets (feed/activity-trim) leave Trim out.
        assertTrue(ActivityPageTexts.ownerMenu(page.copy(canTrim = false)).none { it.action == ActivityMenuAction.Trim })
        assertEquals(ActivityDetailEvent.Trim, ActivityPageTexts.ownerMenu(page).single { it.action == ActivityMenuAction.Trim }.event())
    }

    /** feed/bluesky-cross-post: only a session that may delete the post offers to, and another says to sign in again. */
    @Test
    fun aPostedActivitysDeleteOffersThePostToASessionThatMayDeleteIt() {
        val posted = manage.copy(members = 0, blueskyPost = true)
        val plain = AppText.named("delete_activity_message")
        assertEquals(listOf(false, true), ActivityPageTexts.deleteChoices(posted).map { it.deletePost })
        assertEquals(AppText.named("delete_activity_message_posted", plain), ActivityPageTexts.deleteMessage(posted))
        val older = posted.copy(canDeletePost = false)
        assertEquals(listOf(false), ActivityPageTexts.deleteChoices(older).map { it.deletePost })
        assertEquals(AppText.named("delete_activity_message_posted_sign_in", plain), ActivityPageTexts.deleteMessage(older))
    }

    @Test
    fun aRichRidesSectionsNameEachCardInOrderThenSegmentsAndAllData() {
        val ride = checkNotNull(ActivityDetailMosaicSamples.variants.getValue("photos").content.data)
        val keys = ActivityPageTexts.jumps(ride).map { it.key }
        val cards = ride.page.cards.map { PageJump.card(it.section) }
        assertEquals(listOf(PageJump.OVERVIEW) + cards + listOf(PageJump.SEGMENTS, PageJump.ALL_DATA), keys)
        // The lead first, as the page lays its cards out, and a card's section opens the strip it names.
        assertEquals(DetailSection.Power, ActivityPageTexts.jumps(ride)[1].card)
        assertTrue(cards.contains(PageJump.card(DetailSection.Laps)))
        assertAllExist(ActivityPageTexts.jumps(ride).map { it.label })
    }

    @Test
    fun aManualWalkHasOnlyItsOverviewSection() {
        val walk = checkNotNull(ActivityDetailMosaicSamples.variants.getValue("minimal").content.data)
        assertEquals(listOf(PageJump.OVERVIEW), ActivityPageTexts.jumps(walk).map { it.key })
    }

    @Test
    fun deletingAGroupedActivityAsksWhetherTheOthersGo() {
        val choices = ActivityPageTexts.deleteChoices(manage)
        assertEquals(listOf(ActivityDetailEvent.Delete(true), ActivityDetailEvent.Delete(false)), choices.map { it.event() })
        assertEquals(
            listOf(ActivityDetailEvent.Delete(false)),
            ActivityPageTexts.deleteChoices(manage.copy(members = 0)).map { it.event() },
        )
    }

    /** feed/bluesky-cross-post: the post is kept unless the last button is chosen. */
    @Test
    fun deletingAPostedActivityOffersToDeleteThePostToo() {
        val posted = manage.copy(members = 0, otherRecordings = 0, blueskyPost = true)
        assertEquals(
            listOf(ActivityDetailEvent.Delete(false), ActivityDetailEvent.Delete(false, deletePost = true)),
            ActivityPageTexts.deleteChoices(posted).map { it.event() },
        )
        assertEquals(
            AppText.named("delete_activity_message_posted", AppText.named("delete_activity_message")),
            ActivityPageTexts.deleteMessage(posted),
        )
    }

    /** feed/formy-mirror: another app's copy at the activity's rkey is named in the confirmation, since deleting deletes it too. */
    @Test
    fun deletingAnActivityAnotherAppAlsoHoldsSaysItGoesFromThereToo() {
        val alone = manage.copy(members = 0, otherRecordings = 0)
        assertEquals(AppText.named("delete_activity_message"), ActivityPageTexts.deleteMessage(alone))
        assertEquals(
            AppText.named(
                "delete_activity_message_with",
                AppText.named("delete_activity_message"),
                AppText.named("delete_activity_other_app_named", AppText.written("treeline.world")),
            ),
            ActivityPageTexts.deleteMessage(alone.copy(otherAppCopy = true, otherApp = "treeline.world")),
        )
        assertEquals(
            AppText.named(
                "delete_activity_message_with",
                AppText.named("delete_activity_message"),
                AppText.named("delete_activity_other_app"),
            ),
            ActivityPageTexts.deleteMessage(alone.copy(otherAppCopy = true)),
        )
    }

    @Test
    fun reportIsOfferedOnSomeoneElsesActivity() {
        val page = ActivityDetailSamples.page
        assertEquals("Bob", ActivityPageTexts.reportEvent(page.copy(reporting = page.reporting.copy(available = true)), "Bob")?.authorName)
        assertNull(ActivityPageTexts.reportEvent(page.copy(isOwn = true), "Bob"))
    }

    @Test
    fun everyNameTheTextsChooseHasItsString() {
        val page = ActivityDetailSamples.page
        val export = ActivityExportState(persistentListOf(ExportFormat.GPX), original = OriginalFile("ride.fit", "fit"))
        val texts =
            listOf(
                ActivityPageTexts.title,
                ActivityPageTexts.more,
                ActivityPageTexts.like,
                ActivityPageTexts.likesToggle(true),
                ActivityPageTexts.likesToggle(false),
                ActivityPageTexts.togetherWith,
                ActivityPageTexts.groupLeft,
                ActivityPageTexts.groupButton(OwnGroupState(left = true)),
                ActivityPageTexts.groupButton(OwnGroupState(left = false)),
                ActivityPageTexts.leaveCopyGroup,
                ActivityPageTexts.addPeople,
                ActivityPageTexts.hiddenTitle,
                ActivityPageTexts.hiddenMessage,
                ActivityPageTexts.hiddenShow,
                ActivityPageTexts.report,
                ActivityPageTexts.cancel,
                ActivityPageTexts.deleteTitle,
                ActivityPageTexts.deleteMessage(manage.copy(members = 0)),
                ActivityPageTexts.deleteMessage(manage.copy(members = 0, otherAppCopy = true)),
                ActivityPageTexts.deleteMessage(manage.copy(otherAppCopy = true, otherApp = "treeline.world")),
                ActivityPageTexts.splitTitle,
                ActivityPageTexts.splitMessage,
                ActivityPageTexts.split,
                ActivityPageTexts.exportTitle,
                ActivityPageTexts.exportAction(export),
                ActivityPageTexts.exportAction(export.copy(formats = persistentListOf())),
                ActivityPageTexts.exportOriginal,
                ActivityPageTexts.exportOriginalExplained,
                ActivityPageTexts.exportDownload,
                ActivityPageTexts.exportRebuilt,
                ActivityPageTexts.exportPreparing,
                ActivityPageTexts.exportNote(export, 0),
                ActivityPageTexts.exportNote(export.copy(hasLaps = true), 0),
                ActivityPageTexts.exportNote(export.copy(hasTypedFigures = true), 0),
                ActivityPageTexts.exportNote(export.copy(isMoved = true), 0),
                ActivityPageTexts.exportNote(typedDive, 0),
                ActivityPageTexts.exportNote(typedDive, 1),
            ) +
                ActivityPageTexts.notices(
                    page.copy(visibilityWaiting = true, zoneAdded = true, segmentCreated = true, diveSiteCreated = true),
                ) +
                ActivityPageTexts.ownerMenu(page.copy(manage = manage, canCreateSegment = true, canCreateDiveSite = true)).map {
                    it.label
                } +
                ActivityPageTexts.deleteChoices(manage).map { it.label } +
                ExportFormat.entries.map(ActivityPageTexts::formatName)
        assertAllExist(texts)
    }

    @Test
    fun everyNameTheRecordingAndCombineTextsChooseHasItsString() {
        val page = ActivityDetailSamples.page
        val texts =
            listOf(
                ActivityPageTexts.combine,
                ActivityPageTexts.notNow,
                ActivityPageTexts.dontCombine,
                ActivityPageTexts.combineMessage(
                    CombineSuggestionState(CombineCue.Break, page.activity, asPrompt = false),
                    NOW,
                    TimeZone.UTC,
                ),
                RecordingTexts.recordingOf,
                RecordingTexts.openRecorded,
                RecordingTexts.recordings,
                RecordingTexts.memberOf,
                RecordingTexts.openCombined,
                RecordingTexts.members,
            ) + CombineCue.entries.map(ActivityPageTexts::combineCue)
        assertAllExist(texts)
    }

    /** feed/activity-export: each format's note says what that format has no place for. */
    @Test
    fun aTypedDivesNoteIsAboutTheFormatPicked() {
        assertEquals(AppText.named("export_note_dive_fit"), ActivityPageTexts.exportNote(typedDive, 0))
        assertEquals(AppText.named("export_note_dive_uddf"), ActivityPageTexts.exportNote(typedDive, 1))
        // One from a logbook, with no profile, that its athlete corrected.
        assertEquals(
            AppText.named("text_sentence_pair", AppText.named("export_note_dive_fit"), AppText.named("export_note_typed")),
            ActivityPageTexts.exportNote(typedDive.copy(hasTypedFigures = true), 0),
        )
    }

    /** feed/activity-export: a moved recording's note says its times are the corrected ones, whatever else it says. */
    @Test
    fun aMovedRecordingsNoteSaysSo() {
        val export = ActivityExportState(persistentListOf(ExportFormat.GPX))
        val moved = AppText.named("export_note_moved")
        for (state in listOf(export, export.copy(hasTypedFigures = true), typedDive)) {
            assertFalse(moved in parts(ActivityPageTexts.exportNote(state, 0)))
            assertTrue(moved in parts(ActivityPageTexts.exportNote(state.copy(isMoved = true), 0)))
        }
    }

    private fun parts(text: AppText): List<AppText> =
        listOf(text) + ((text as? AppText.Named)?.args.orEmpty().filterIsInstance<AppText>().flatMap(::parts))

    private fun assertAllExist(texts: List<AppText>) {
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }

    private companion object {
        val NOW: Instant = Instant.parse("2026-06-01T18:00:00Z")
        val ASKED = setOf(ActivityMenuAction.Split, ActivityMenuAction.Export, ActivityMenuAction.Delete)
    }
}
