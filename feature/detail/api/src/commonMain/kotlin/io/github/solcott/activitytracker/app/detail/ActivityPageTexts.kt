package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.activitylist.CardCount
import io.github.solcott.activitytracker.app.activitylist.LockLine
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.segment.EffortTexts
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.segment.TrackTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StartText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.activity.CombineCue
import io.github.solcott.activitytracker.data.activity.ExportFormat
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import io.github.solcott.activitytracker.lexicon.app.waterKindOf
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

/** What an owner's menu item does: one that sends its [ActivityMenuItem.event] at once, or one the UI asks about first. */
enum class ActivityMenuAction {
    Edit,
    Combine,
    AddRecording,
    Split,
    Ungroup,
    HideStart,
    HideEnd,
    CreateSegment,
    CreateDiveSite,
    CreateSpot,
    Trim,
    Export,
    Delete,
}

/** An item of the owner's "…" menu: its [label] and what it does. [destructive] marks Delete. */
@Immutable
class ActivityMenuItem(val label: AppText, val action: ActivityMenuAction, val destructive: Boolean = false) {
    /** What choosing it sends; null for Split, Export and Delete, which the UI confirms or opens a sheet for first. */
    fun event(): ActivityDetailEvent? =
        when (action) {
            ActivityMenuAction.Edit -> ActivityDetailEvent.Edit
            ActivityMenuAction.Combine -> ActivityDetailEvent.Combine
            ActivityMenuAction.AddRecording -> ActivityDetailEvent.AddRecording
            ActivityMenuAction.Ungroup -> ActivityDetailEvent.Ungroup
            ActivityMenuAction.HideStart -> ActivityDetailEvent.HideStart
            ActivityMenuAction.HideEnd -> ActivityDetailEvent.HideEnd
            ActivityMenuAction.CreateSegment -> ActivityDetailEvent.CreateSegment
            ActivityMenuAction.CreateDiveSite -> ActivityDetailEvent.CreateDiveSite
            ActivityMenuAction.CreateSpot -> ActivityDetailEvent.CreateSpot
            ActivityMenuAction.Trim -> ActivityDetailEvent.Trim
            ActivityMenuAction.Split,
            ActivityMenuAction.Export,
            ActivityMenuAction.Delete -> null
        }
}

/** A button of the delete confirmation: its [label], and whether it takes the other recordings or members too. */
@Immutable
class ActivityDeleteChoice(val label: AppText, val withRecordings: Boolean, val deletePost: Boolean = false) {
    /** What choosing it sends. */
    fun event(): ActivityDetailEvent = ActivityDetailEvent.Delete(withRecordings, deletePost)
}

/**
 * What the activity page says beyond its figures (feed/activity-page-layout, dev/shared-display-text), and the conditions both UIs ask: the
 * like and likers buttons, Together with, the owner's and others' menus, the delete and split confirmations, the export sheet, the notices,
 * the dive site line, the recordings and members, and the combine suggestion. The Compose page and the native one resolve these.
 */
@Suppress("TooManyFunctions") // One per line of the page, so both UIs ask the same.
object ActivityPageTexts {
    val title: AppText = AppText.named("detail_title")
    val more: AppText = AppText.named("detail_more")

    /** On the owner's own shared activity: it's read-only here until brought in (feed/formy-adoption). */
    val bringInExplained: AppText = AppText.named("shared_bring_in_explained")

    /** The owner's action on their own shared activity: opens its import preview. */
    val bringIn: AppText = AppText.named("shared_bring_in")

    /** Like, the like icon's name on someone else's activity in the action row. */
    val like: AppText = AppText.named("like_content_description")

    /**
     * The like count in the action row: "3", read "3 likes"; none at zero, unless the likers list is open, so hiding it stays offered when
     * the last like goes.
     */
    fun likes(page: ActivityDetailPage): CardCount? =
        CardCount.of(page.activity.likeCount, "like_count")
            ?: CardCount(AppText.whole(0), AppText.count("like_count", 0)).takeIf { page.likesList != null }

    /** Whether the page offers Show likes: someone liked it, or the list is open (hiding stays offered if the last like goes). */
    fun showsLikesToggle(page: ActivityDetailPage): Boolean = page.activity.likeCount > 0 || page.likesList != null

    fun likesToggle(shown: Boolean): AppText = AppText.named(if (shown) "detail_hide_likes" else "detail_show_likes")

    val togetherWith: AppText = AppText.named("detail_together_with")
    val groupLeft: AppText = AppText.named("detail_group_left")

    /** Leave group, or Rejoin group once the owner left it. */
    fun groupButton(own: OwnGroupState): AppText = AppText.named(if (own.left) "detail_group_rejoin" else "detail_group_leave")

    /** What the group button sends. */
    fun groupEvent(own: OwnGroupState): ActivityDetailEvent =
        if (own.left) ActivityDetailEvent.RejoinGroup else ActivityDetailEvent.LeaveGroup

    val leaveCopyGroup: AppText = AppText.named("detail_leave_copy_group")
    val addPeople: AppText = AppText.named("detail_add_people")

    /**
     * What a write from the page did or is doing: a visibility change waiting to upload, a privacy zone added, a segment or dive site
     * published.
     */
    fun notices(page: ActivityDetailPage): List<AppText> =
        listOfNotNull(
            AppText.named("visibility_change_waiting").takeIf { page.visibilityWaiting },
            AppText.named("detail_zone_added").takeIf { page.zoneAdded },
            AppText.named("detail_segment_created").takeIf { page.segmentCreated },
            createdSite(page.activity).takeIf { page.diveSiteCreated },
        )

    /** What publishing a site from [activity] made: a spot from a board session or open-water swim, else a dive site. */
    private fun createdSite(activity: ActivityView): AppText =
        if (SiteKind.waterKindOf(activity.record.sport, activity.record.subSport) != null) AppText.named("spot_created")
        else AppText.named("detail_dive_site_created")

    /** The owner's prompt on a spotless board session or open-water swim (sites/water-spots): its title. */
    val spotPromptTitle: AppText = AppText.named("spot_prompt_title")

    /** The prompt's line, worded for a session or a swim. */
    fun spotPromptLine(activity: ActivityView): AppText =
        AppText.named(if (activity.record.sport == Sport.SWIM) "spot_prompt_line_swim" else "spot_prompt_line")

    /** The prompt's button, Add spot. */
    val addSpot: AppText = AppText.named("detail_create_spot")

    /**
     * The dive's site (sites/site-visits): the site it visits, by its current name and its status unless active, which opens its page
     * ([opensDiveSite]); or the logbook's own site text when it visits none the viewer may see; null for neither.
     */
    fun diveSite(activity: ActivityView): AppText? {
        // A climb's crag and a session's spot have their own cards (sites/crags, sites/water-spots).
        val visited = activity.site?.takeIf { it.kind == SiteKind.DIVE }
        if (visited != null) return PlaceTexts.withStatus(AppText.written(visited.name), visited.status)
        return activity.record.dive?.site?.let(AppText::written)
    }

    /** The dive site line opens the site's page: the dive visits one the viewer may see. */
    fun opensDiveSite(activity: ActivityView): Boolean = activity.site?.let { it.kind == SiteKind.DIVE } == true

    /** The page's title line: the activity's title, or its type when untitled. */
    fun heading(activity: ActivityView): AppText =
        activity.record.title?.let(AppText::written) ?: LabelText.activityType(activity.record.activityType)

    /** The type under a titled activity's heading; null when the heading already is the type. */
    fun typeLine(activity: ActivityView): AppText? =
        if (activity.record.title != null) LabelText.activityType(activity.record.activityType) else null

    /**
     * Whether the page has lines about managing the recording after its header (feed/activity-page-layout): its other recordings or the
     * activity it's one of, its members or the combined activity it's in, the combine suggestion's banner, an error or a notice.
     */
    fun showsManageLines(page: ActivityDetailPage): Boolean {
        val activity = page.activity
        return !activity.recordings.isNullOrEmpty() ||
            activity.record.recordingOf != null ||
            !activity.members.isNullOrEmpty() ||
            activity.combinedInto != null ||
            page.combineSuggestion?.asPrompt == false ||
            page.manage?.error != null ||
            page.manage?.stillPosted != null ||
            page.routeError != null ||
            notices(page).isNotEmpty()
    }

    /** The author, by the name the app shows them. */
    fun author(activity: ActivityView): AppText = LabelText.name(activity.author)

    /** Whether the page waits behind the hidden warning: the labels hide it and the viewer hasn't chosen to see it here. */
    fun waitsHidden(page: ActivityDetailPage): Boolean =
        ModerationDecision.of(page.activity.labels, page.activity.author.labels, page.isOwn) == ModerationDecision.Hidden &&
            Revealed.hiddenKey(page.activity.uri.value) !in page.revealed

    /** The key the hidden warning's View anyway sends to [ActivityDetailPage.revealed]. */
    fun hiddenKey(page: ActivityDetailPage): String = Revealed.hiddenKey(page.activity.uri.value)

    val hiddenTitle: AppText = AppText.named("label_hidden_title")
    val hiddenMessage: AppText = AppText.named("label_hidden_message")
    val hiddenShow: AppText = AppText.named("label_hidden_show")

    /** What the map draws ([ActivityDetailPage.route]) for a native map; null with no route. */
    fun routeMap(page: ActivityDetailPage): RouteMap? = page.route?.routeMap

    /** The map's lock on the owner's page, when the Map category is narrower than the activity; null otherwise. */
    fun mapLock(page: ActivityDetailPage): LockLine? =
        page.page.mapMark?.let { mark ->
            VisibilityTexts.lock(DetailCategory.MAP, mark)?.let {
                LockLine(it, VisibilityTexts.lockDescription(DetailCategory.MAP, mark) ?: it)
            }
        }

    /** The Routes card's Ticks mark on the owner's page, when Ticks is narrower than the activity (climbing/route-ticks); else null. */
    fun ticksLock(page: ActivityDetailPage): LockLine? =
        page.ticksMark?.let { mark ->
            VisibilityTexts.lock(DetailCategory.TICKS, mark)?.let {
                LockLine(it, VisibilityTexts.lockDescription(DetailCategory.TICKS, mark) ?: it)
            }
        }

    /** [section]'s card's caption on a combined activity: the devices its data came from, in time order; null otherwise. */
    fun sourceCaption(page: ActivityDetailPage, section: DetailSection): AppText? =
        page.chartSources.firstOrNull { it.section == section }?.members?.let(RecordingTexts::sourceCaption)

    /** A narrower category's badge beside a figure or a card's title, and what a screen reader says for it; null for none. */
    fun mark(mark: String?): AppText? = mark?.let(VisibilityTexts::badge)

    fun markDescription(mark: String?): AppText? = mark?.let(VisibilityTexts::badgeDescription)

    /** The heading over the strips, the charts that aren't open. */
    val moreCharts: AppText = AppText.named("detail_more_charts")

    /**
     * The sections a one-column page's section bar lists (feed/activity-page-layout), in page order: Overview, each card, Segments when it
     * has efforts, and All data when it's offered.
     */
    fun jumps(page: ActivityDetailPage): List<PageJump> = buildList {
        add(PageJump(PageJump.OVERVIEW, AppText.named("detail_jump_overview")))
        page.page.cards.forEach { add(PageJump(PageJump.card(it.section), FigureTexts.cardTitle(it), it.section)) }
        if (page.segments.isNotEmpty()) add(PageJump(PageJump.SEGMENTS, segmentsHeading))
        if (ActivityDataTexts.offered(page.data)) add(PageJump(PageJump.ALL_DATA, ActivityDataTexts.rowTitle))
    }

    val segmentsHeading: AppText = AppText.named("detail_section_segments")

    /** What [groups]' efforts were, at the end of the Segments heading ("2 PRs, 3 first times"); null with neither. */
    fun segmentsSummary(groups: List<SegmentEffortGroup>): AppText? {
        val efforts = groups.flatMap { group -> group.rows.map { it.effort } }
        return AppText.joined(
            listOfNotNull(
                AppText.countOrNull("logbook_prs", efforts.count(EffortTexts::isPr)),
                AppText.countOrNull("segment_first_times", efforts.count(EffortTexts::isFirstTime)),
            ),
        )
    }

    val liftsHeading: AppText = AppText.named("detail_section_lifts")
    val tracksHeading: AppText = TrackTexts.tracksHeading

    /** "Ridden 3 times". */
    fun liftRides(lift: LiftRides): AppText =
        AppText.Plural("detail_lift_rides", lift.rides, persistentListOf(AppText.written("${lift.rides}")))

    /** The time on a lift, in all its rides. */
    fun liftTime(lift: LiftRides): String = StatText.duration(lift.elapsedSeconds)

    /** What opening an effort sends: its segment, and whether it was an e-bike ride's. */
    fun openEffort(effort: EffortView): ActivityDetailEvent = ActivityDetailEvent.SegmentOpened(effort.segment.uri, effort.eBike == true)

    /** What opening a lift sends. */
    fun openLift(lift: LiftRides): ActivityDetailEvent = ActivityDetailEvent.SegmentOpened(lift.segment)

    // The owner's menu.

    /**
     * The owner's "…" menu: Edit, Combine with… and Add a recording… unless it's a member or full, Split on a combined activity, Ungroup
     * when it's grouped with just one other, Hide this start and end when its track can be read, Create segment and Create dive site when
     * they can be made from it, Export when it has data to export, and Delete. Empty on someone else's activity.
     */
    fun ownerMenu(page: ActivityDetailPage): List<ActivityMenuItem> {
        val manage = page.manage ?: return emptyList()
        return buildList {
            add(ActivityMenuItem(AppText.named("action_edit"), ActivityMenuAction.Edit))
            if (manage.canCombine) {
                add(ActivityMenuItem(AppText.named("detail_combine"), ActivityMenuAction.Combine))
                add(
                    ActivityMenuItem(
                        AppText.named("detail_add_recording"),
                        ActivityMenuAction.AddRecording,
                    ),
                )
            }
            if (manage.members > 0) add(ActivityMenuItem(AppText.named("detail_split"), ActivityMenuAction.Split))
            if (manage.canUngroup) add(ActivityMenuItem(AppText.named("detail_ungroup"), ActivityMenuAction.Ungroup))
            if (page.canHideRouteEnds) {
                add(ActivityMenuItem(AppText.named("detail_hide_start"), ActivityMenuAction.HideStart))
                add(ActivityMenuItem(AppText.named("detail_hide_end"), ActivityMenuAction.HideEnd))
            }
            if (page.canCreateSegment) {
                add(
                    ActivityMenuItem(
                        AppText.named("detail_create_segment"),
                        ActivityMenuAction.CreateSegment,
                    ),
                )
            }
            if (page.canCreateDiveSite) {
                add(
                    ActivityMenuItem(
                        AppText.named("detail_create_dive_site"),
                        ActivityMenuAction.CreateDiveSite,
                    ),
                )
            }
            if (page.canCreateSpot) add(ActivityMenuItem(AppText.named("detail_create_spot"), ActivityMenuAction.CreateSpot))
            if (page.canTrim) add(ActivityMenuItem(AppText.named("trim_title"), ActivityMenuAction.Trim))
            if (page.export != null) add(ActivityMenuItem(AppText.named("detail_export"), ActivityMenuAction.Export))
            add(ActivityMenuItem(AppText.named("detail_delete"), ActivityMenuAction.Delete, destructive = true))
        }
    }

    /** Whether the owner's menu can be opened: no delete or ungroup is running. */
    fun menuEnabled(manage: ActivityManage): Boolean = !manage.busy

    val report: AppText = AppText.named("report_activity")

    /** Whom a report names: the author's display name, or their handle with its `@`. */
    fun reportName(activity: ActivityView): AppText = LabelText.shownName(activity.author)

    /** Someone else's page offers Report, when reporting is available. */
    fun offersReport(page: ActivityDetailPage): Boolean = !page.isOwn && page.reporting.available

    /** Report on someone else's activity, naming its author as [authorName] reads; null when [offersReport] isn't. */
    fun reportEvent(page: ActivityDetailPage, authorName: String): ReportingEvent.Open? {
        val activity = page.activity
        if (!offersReport(page)) return null
        return ReportingEvent.Open(
            ReportTarget.Activity(
                activity.uri,
                activity.cid,
                activity.author.did,
                isPublic = activity.visibilityOrPublic == Visibility.PUBLIC,
            ),
            authorName,
        )
    }

    val cancel: AppText = AppText.named("action_cancel")
    val deleteTitle: AppText = AppText.named("delete_activity_title")

    /** The delete confirmation's message: with [ActivityManage.otherRecordings] and members, whether they go too. */
    fun deleteMessage(manage: ActivityManage): AppText {
        val others = manage.otherRecordings + manage.members
        val message =
            if (others == 0) {
                AppText.named("delete_activity_message")
            } else {
                AppText.Plural("delete_activity_group_message", others, persistentListOf(AppText.written("$others")))
            }
        val withPost =
            when {
                !manage.blueskyPost -> message
                manage.canDeletePost -> AppText.named("delete_activity_message_posted", message)
                else -> AppText.named("delete_activity_message_posted_sign_in", message)
            }
        if (!manage.otherAppCopy) return withPost
        // feed/formy-mirror: deleting it here deletes the copy another app keeps at its record key too.
        val app = manage.otherApp
        val also =
            if (app == null) AppText.named("delete_activity_other_app")
            else AppText.named("delete_activity_other_app_named", AppText.written(app))
        return AppText.named("delete_activity_message_with", withPost, also)
    }

    /**
     * The delete confirmation's buttons: Delete; or, with other recordings or members, Delete all and Delete only this one. A posted
     * activity's (feed/bluesky-cross-post) keep its Bluesky post, and a last button deletes the post too, with the first choice's reach, in
     * a session that may.
     */
    fun deleteChoices(manage: ActivityManage): List<ActivityDeleteChoice> {
        val choices = keepPostChoices(manage)
        if (!manage.offersPostDelete) return choices
        val first = choices.first()
        return choices + ActivityDeleteChoice(AppText.named("delete_activity_and_post"), first.withRecordings, deletePost = true)
    }

    private fun keepPostChoices(manage: ActivityManage): List<ActivityDeleteChoice> {
        val others = manage.otherRecordings + manage.members
        if (others == 0) return listOf(ActivityDeleteChoice(AppText.named("detail_delete"), withRecordings = false))
        return listOf(
            ActivityDeleteChoice(
                AppText.Plural("delete_activity_all", others, persistentListOf(AppText.written("${others + 1}"))),
                withRecordings = true,
            ),
            ActivityDeleteChoice(AppText.named("delete_activity_only_this"), withRecordings = false),
        )
    }

    val splitTitle: AppText = AppText.named("split_activity_title")
    val splitMessage: AppText = AppText.named("split_activity_message")
    val split: AppText = AppText.named("detail_split")

    // The export sheet.

    val exportTitle: AppText = AppText.named("export_title")

    /** The sheet's action: Export the rebuilt format picked, or Download when there's only the original. */
    fun exportAction(export: ActivityExportState): AppText =
        AppText.named(if (export.formats.isNotEmpty()) "export_action" else "export_original_download")

    /** What the sheet's action sends with the [selected] format. */
    fun exportEvent(export: ActivityExportState, selected: Int): ActivityDetailEvent? =
        when {
            export.busy -> null
            export.formats.isNotEmpty() -> ActivityDetailEvent.Export(export.formats[selected.coerceIn(0, export.formats.lastIndex)])
            else -> ActivityDetailEvent.DownloadOriginal
        }

    /** How many rebuilt formats the sheet offers, and the [index]th's name. */
    fun formatCount(export: ActivityExportState): Int = export.formats.size

    fun formatName(export: ActivityExportState, index: Int): AppText = formatName(export.formats[index])

    fun formatName(format: ExportFormat): AppText =
        AppText.named(
            when (format) {
                ExportFormat.GPX -> "export_format_gpx"
                ExportFormat.TCX -> "export_format_tcx"
                ExportFormat.FIT -> "export_format_fit"
                ExportFormat.UDDF -> "export_format_uddf"
            },
        )

    val exportOriginal: AppText = AppText.named("export_original")
    val exportOriginalExplained: AppText = AppText.named("export_original_explained")
    val exportDownload: AppText = AppText.named("export_original_download")
    val exportRebuilt: AppText = AppText.named("export_rebuilt")
    val exportPreparing: AppText = AppText.named("export_preparing")

    private fun noted(note: AppText, vararg more: AppText?): AppText =
        more.filterNotNull().fold(note) { said, next -> AppText.named("text_sentence_pair", said, next) }

    /**
     * What a rebuilt file lacks, that it holds the full route, and what of it the athlete corrected; or, for a dive typed by hand, that it
     * has no profile to give and what the format picked, the one at [index], has no place for.
     */
    fun exportNote(export: ActivityExportState, index: Int): AppText {
        val moved = AppText.named("export_note_moved").takeIf { export.isMoved }
        val typed = AppText.named("export_note_typed").takeIf { export.hasTypedFigures }
        if (export.summaryOnly) {
            val uddf = export.formats.getOrNull(index) == ExportFormat.UDDF
            return noted(AppText.named(if (uddf) "export_note_dive_uddf" else "export_note_dive_fit"), moved, typed)
        }
        val note = AppText.named(if (export.hasLaps) "export_note_with_laps" else "export_note")
        return noted(note, moved, typed)
    }

    // The combine suggestion.

    /** What the suggestion looks like, as a question ([RecordingTexts.combineCue]). */
    fun combineCue(cue: CombineCue): AppText = RecordingTexts.combineCue(cue)

    /** "Combine this with Morning Ride (Today at 7:05 AM)?", or "Add this to …" when the other is a combined activity. */
    fun combineMessage(suggestion: CombineSuggestionState, now: Instant, zone: TimeZone): AppText {
        val record = suggestion.other.record
        val start = StartText.of(FigureValue.StartTime(record.startedAt.epochSeconds, record.utcOffset, dateOnly = false), now, zone)
        val name = record.title?.let(AppText::written) ?: LabelText.activityType(record.activityType)
        return AppText.named(
            if (record.combined != null) "combine_suggestion_member_message" else "combine_suggestion_message",
            name,
            start,
        )
    }

    val combine: AppText = AppText.named("combine_suggestion_combine")
    val notNow: AppText = AppText.named("combine_suggestion_not_now")
    val dontCombine: AppText = AppText.named("combine_suggestion_dont")
}

/**
 * A section of the activity page, as its section bar's menu lists it: [key] names the list item it scrolls to, and [card] the card it
 * opens, if any. A class so Swift can read a list of them.
 */
@Immutable
class PageJump(val key: String, val label: AppText, val card: DetailSection? = null) {
    companion object {
        const val OVERVIEW = "overview"
        const val SEGMENTS = "segments"

        /** Together with, which the header's "with Bob" scrolls to. */
        const val GROUP = "group"
        const val ALL_DATA = "allData"

        /** A climb's Routes card. */
        const val ROUTES = "routes"

        /** The Summits and passes card, which the header's first visits scroll to. */
        const val SITES = "sites-reached"

        /** The key of [section]'s card in the page's list. */
        fun card(section: DetailSection): String = "card/${section.name}"
    }
}
