package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.moderation.BlockTexts
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Every report on the segment at [segment] (segments/trail-reports), titled with its [name] (loaded when absent, as from a link): the last
 * 14 days first, then older ones.
 */
@CircuitSerializable(SessionScope::class) data class TrailReportsScreen(val segment: String, val name: String? = null) : Screen

@Immutable
data class TrailReportsState(
    val name: String,
    /** The reports as rows, newest first, a page at a time (ui/content-loading). */
    val reports: PagedState<TrailReportRow, Unit> = pagedStateOf(),
    /** Report on others' reports (moderation/reports). */
    val reporting: Reporting = Reporting(),
    /** Why the last delete or block failed. */
    val error: UiError? = null,
    /** The one report open to its note and photos (the newest at first); null with all closed. */
    val openReport: String? = null,
    val eventSink: (TrailReportsEvent) -> Unit = {},
) : CircuitUiState {
    /**
     * "Last 14 days · 5 reports" or "Older · 3" over the row at [index] of [reports]' items when it starts its section (the first row, or
     * the first older one), counting the section's rows read so far; else null.
     */
    fun heading(index: Int): AppText? {
        val row = reports.items.getOrNull(index) ?: return null
        val starts = reports.items.getOrNull(index - 1)?.current != row.current
        return TrailReportTexts.heading(row.current, reports.items.count { it.current == row.current }).takeIf { starts }
    }

    /** Whether [row] is the one open. */
    fun isOpen(row: TrailReportRow): Boolean = openReport == row.uri

    /** Whether [row] is the last of its section, so its card ends under it. */
    fun endsSection(index: Int): Boolean {
        val row = reports.items.getOrNull(index) ?: return false
        val next = reports.items.getOrNull(index + 1)
        return next == null || next.current != row.current
    }
}

/**
 * One report as the list shows it: under the "Last 14 days" or "Older" heading ([current]), its [author] and [age], tags, note and photos;
 * the viewer's own ([own]) offers Delete, anyone else's Report and Block.
 */
@Immutable
data class TrailReportRow(
    val uri: String,
    val cid: String,
    val author: String,
    val authorDid: String,
    /** Who it is from's picture: the club's when it is [club]'s, else the author's. */
    val avatar: String?,
    val age: AppText,
    val tags: ImmutableList<AppText> = persistentListOf(),
    val note: String? = null,
    val photos: ImmutableList<PhotoThumb> = persistentListOf(),
    val current: Boolean = true,
    val own: Boolean = false,
    /** The organization it was posted for, while its author may post for it (segments/trail-reports); null for the author's own. */
    val club: String? = null,
    /** [club]'s DID, which gives its avatar's tone; its picture is then [avatar], drawn as a club's rounded square. */
    val clubDid: String? = null,
) {
    val shownTags: List<AppText>
        get() = tags.toList()

    val shownPhotos: List<PhotoThumb>
        get() = photos.toList()

    /** The strip's title: who posted it and when ("Maya Chen · 2 days ago"). */
    val title: AppText
        get() = AppText.dotted(club?.let { AppText.named("trail_report_from_club", AppText.written(it)) } ?: AppText.written(author), age)

    /** The strip's summary: its tags and photo count ("Muddy, Downed tree · 2 photos"); null with neither. */
    val summary: AppText?
        get() = TrailReportTexts.summary(this)

    /** Block's confirmation, naming the report's author. */
    val blockTitle: AppText
        get() = BlockTexts.confirmTitle(AppText.written(author))
}

sealed interface TrailReportsEvent {
    data object Back : TrailReportsEvent

    data object Retry : TrailReportsEvent

    data object LoadMore : TrailReportsEvent

    /** Deletes the viewer's own report [uri]. */
    data class Delete(val uri: String) : TrailReportsEvent

    /** Opens the report sheet on the report [uri]. */
    data class Report(val uri: String) : TrailReportsEvent

    /** Blocks the author of the report [uri], after the usual confirmation. */
    data class Block(val uri: String) : TrailReportsEvent

    /** Opens photo [position] (from 1) of the report [uri] in the viewer. */
    data class OpenPhoto(val uri: String, val position: Int) : TrailReportsEvent

    data object DismissError : TrailReportsEvent

    /** Opens the report [uri], closing the one open, or closes it when it's the one open. */
    data class ToggleReport(val uri: String) : TrailReportsEvent
}

/**
 * Trail photos full screen (segments/trail-reports): those of one segment's reports ([segment]) or of a trail's ([path]), opened on the
 * riders' photo [start] (from 0, counting riders' photos only, so the official ones a trail's lead with never shift it), or with [official]
 * on the first official photo (segments/path-media). With [section], a trail's section whose official photo then leads them, before the
 * trail's own.
 */
@CircuitSerializable(SessionScope::class)
data class TrailPhotosScreen(
    val segment: String? = null,
    val path: String? = null,
    val start: Int = 0,
    val section: String? = null,
    val official: Boolean = false,
) : Screen

@Immutable
data class TrailPhotosState(
    /** The photos read so far, newest first; null until the first page loads. */
    val content: ContentState<ImmutableList<TrailPhotoPage>?> = ContentState(null),
    /** The photo shown, from 0. */
    val index: Int = 0,
    /** How many photos there are in all, for "1 of 16"; null until known. */
    val total: Int? = null,
    val reporting: Reporting = Reporting(),
    val error: UiError? = null,
    val eventSink: (TrailPhotosEvent) -> Unit = {},
) : CircuitUiState {
    val pages: List<TrailPhotoPage>
        get() = content.data.orEmpty().toList()

    /** "1 of 16". */
    val position: AppText?
        get() =
            pages
                .takeIf { it.isNotEmpty() }
                ?.let { AppText.named("trail_photo_position", AppText.whole(index + 1), AppText.whole(total ?: it.size)) }
}

/**
 * One photo: [url], [alt] text and [blur] reason; its [author], [age] and [tags] ("with a report: Muddy, Downed tree"); the report [report]
 * and its segment [segment] it links to. The viewer's own ([own]) offers Remove from trail, anyone else's Report and Block.
 */
@Immutable
data class TrailPhotoPage(
    val url: String,
    val alt: String?,
    val blur: AppText?,
    val author: String,
    val age: AppText,
    val tags: AppText?,
    val report: String,
    val position: Int,
    val segment: String,
    val own: Boolean,
    /**
     * Its trail's land manager's photo (segments/path-media), credited by [credit] where a rider's names its author; it has no report or
     * segment, and offers no Report, Block or Remove.
     */
    val official: Boolean = false,
    val credit: CreditLine? = null,
    /** The author's avatar, for the caption's person row; null without one. */
    val avatar: String? = null,
) {
    /** "2 days ago · with a report: Muddy, Downed tree", or just the age. */
    val caption: AppText
        get() = tags?.let { AppText.named("trail_photo_with_report", age, it) } ?: age

    /** Whether the viewer offers its report and segment, and Report or Block: a rider's photo, not the land manager's. */
    val fromRider: Boolean
        get() = !official

    /** Block's confirmation, naming the photo's author. */
    val blockTitle: AppText
        get() = BlockTexts.confirmTitle(AppText.written(author))
}

sealed interface TrailPhotosEvent {
    data object Back : TrailPhotosEvent

    data object Retry : TrailPhotosEvent

    /** Shows photo [index] (from 0), loading more when it nears the end of those read. */
    data class Show(val index: Int) : TrailPhotosEvent

    /** Opens the shown photo's report list. */
    data object OpenReport : TrailPhotosEvent

    /** Opens the shown photo's segment. */
    data object OpenSegment : TrailPhotosEvent

    /** Reports the shown photo. */
    data object Report : TrailPhotosEvent

    /** Blocks the shown photo's author, after the usual confirmation. */
    data object Block : TrailPhotosEvent

    /** Removes the viewer's own shown photo from the trail. */
    data object Remove : TrailPhotosEvent

    data object DismissError : TrailPhotosEvent
}
