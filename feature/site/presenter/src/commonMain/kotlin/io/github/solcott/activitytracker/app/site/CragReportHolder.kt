package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoReminder
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.segment.AddPhotos
import io.github.solcott.activitytracker.app.segment.ReportEvent
import io.github.solcott.activitytracker.app.segment.ReportFields
import io.github.solcott.activitytracker.app.segment.ReportSheet
import io.github.solcott.activitytracker.app.segment.SiteReportPhotosScreen
import io.github.solcott.activitytracker.app.segment.SiteReportsScreen
import io.github.solcott.activitytracker.app.segment.WaterStepper
import io.github.solcott.activitytracker.app.segment.rememberReportDraft
import io.github.solcott.activitytracker.data.segments.SiteReports
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.WATER_TEMPS
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * A crag's or water spot's reports as its page shows them (sites/crags, sites/water-spots), with the sink for every [ReportEvent] it uses:
 * the Conditions card from the site's conditions under the land manager's and steward's word, the report sheet (a crag's four tags, or a
 * spot's groups with one answer each, its hazards and the water temperature), a note and photos taken or chosen on the device, and the
 * post. [site] is already the site as the viewer's own reports changed it; any other kind of site has none.
 */
@Composable
@Suppress("CyclomaticComplexMethod") // An event per action on the sheet and its photos.
fun rememberCragReportFields(
    site: SiteView?,
    reports: SiteReports,
    clock: Clock,
    mentions: OwnTextMentions,
    navigator: Navigator,
    offersStatus: Boolean = false,
    openStatus: () -> Unit = {},
    reminder: PhotoReminder = PhotoReminder.Off,
): ReportFields {
    val flights = rememberSingleFlight()
    val zone = remember { TimeZones.device() }
    val draft = rememberReportDraft(SiteReportRecord.MAX_IMAGES, SiteReportRecord.MAX_NOTE_GRAPHEMES, mentions)
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var waterTemp by rememberRetained { mutableStateOf<Int?>(null) }
    val crag = site?.takeIf { it.kind == SiteKind.CRAG || SiteKind.isWater(it.kind) }
    val spot = crag?.takeIf { SiteKind.isWater(it.kind) }

    fun reset() {
        draft.reset()
        waterTemp = null
    }

    fun post(view: SiteView) {
        val chosen = draft.tags
        val text = draft.mentions.savedOver(null)
        val sent = draft.photos.map { it.photo }
        val temp = waterTemp.takeIf { SiteKind.isWater(view.kind) }
        error = null
        flights.launchAction(ReportEvent.Post, UiError.Kind.PostTrailReport, onError = { error = it }) {
            reports.post(StrongRef(view.uri, view.cid), chosen, text, sent, temp)
            reset()
        }
    }

    val mayReport = crag?.viewer?.canReport == true
    return ReportFields(
        card =
            remember(crag, offersStatus) {
                when {
                    spot != null -> SpotPageTexts.card(spot, clock.now(), zone, canWrite = true)
                    else -> crag?.let { CragPageTexts.card(it, clock.now(), zone, canWrite = true, offersStatus) }
                }
            },
        sheet =
            crag
                ?.takeIf { draft.open }
                ?.let { view ->
                    val water = SiteKind.isWater(view.kind)
                    ReportSheet(
                        subtitle = CragPageTexts.subtitle(view),
                        surface = if (water) persistentListOf() else CragPageTexts.toggles(draft.tags),
                        onTrail = persistentListOf(),
                        note = draft.note,
                        noteCount = draft.noteCount,
                        noteFits = draft.noteFits,
                        photos = draft.photos.map { it.choice }.toImmutableList(),
                        descriptions = draft.describer.state(reminder),
                        posting = flights.isRunning(ReportEvent.Post),
                        title = if (water) SpotPageTexts.question else CragPageTexts.question,
                        surfaceTitle = null,
                        offersRides = false,
                        notice = if (water) SpotPageTexts.notice else CragPageTexts.notice,
                        photosLimit = CragPageTexts.photosLimit,
                        groups = if (water) SpotPageTexts.groups(view.kind, draft.tags) else persistentListOf(),
                        mentions = mentions.state(draft.mentions),
                        water = if (water) WaterStepper(waterTemp, SpotPageTexts.waterStart(view)) else null,
                    )
                },
        addPhotos = if (draft.adding) AddPhotos(picked = draft.photos.size) else null,
        error = error,
    ) { event ->
        val view = crag ?: return@ReportFields
        when (event) {
            ReportEvent.Open -> if (mayReport) draft.open = true
            ReportEvent.Close -> reset()
            is ReportEvent.Toggle -> if (event.value in SiteCondition.all) draft.tags = SpotPageTexts.toggled(draft.tags, event.value)
            is ReportEvent.WaterTemp ->
                if (SiteKind.isWater(view.kind)) waterTemp = event.tenths?.takeIf { it in SiteReportRecord.WATER_TEMPS }
            is ReportEvent.AddPicked -> {
                draft.addPicked(event.photos)
                draft.adding = false
            }
            is ReportEvent.RemovePhoto -> draft.removePhoto(event.key)
            ReportEvent.OpenAddPhotos -> if (mayReport && draft.open) draft.adding = true
            ReportEvent.CloseAddPhotos,
            ReportEvent.AddTicked -> draft.adding = false
            ReportEvent.Post -> if (!flights.isRunning(ReportEvent.Post) && draft.postable(more = waterTemp != null)) post(view)
            ReportEvent.DismissError -> error = null
            ReportEvent.OpenStatus -> openStatus()
            is ReportEvent.OpenPhoto -> navigator.goTo(SiteReportPhotosScreen(crag.uri.value, start = event.index))
            ReportEvent.OpenReports -> navigator.goTo(SiteReportsScreen(crag.uri.value, crag.currentName))
            // A crag's photos are only ever new ones, and it has no ride photos or clubs to post as.
            is ReportEvent.TogglePhoto,
            is ReportEvent.ConfirmShare,
            is ReportEvent.PostAs -> Unit
        }
    }
}
