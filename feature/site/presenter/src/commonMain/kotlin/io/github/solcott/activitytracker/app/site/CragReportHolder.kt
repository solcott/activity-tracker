package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.edit.toNewPhoto
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.segment.AddPhotos
import io.github.solcott.activitytracker.app.segment.ReportEvent
import io.github.solcott.activitytracker.app.segment.ReportFields
import io.github.solcott.activitytracker.app.segment.ReportPhotoChoice
import io.github.solcott.activitytracker.app.segment.ReportSheet
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.segment.WaterStepper
import io.github.solcott.activitytracker.data.segments.ReportPhoto
import io.github.solcott.activitytracker.data.segments.SiteReports
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.WATER_TEMPS
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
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
    offersStatus: Boolean = false,
    openStatus: () -> Unit = {},
): ReportFields {
    val flights = rememberSingleFlight()
    val zone = remember { TimeZones.device() }
    var open by rememberRetained { mutableStateOf(false) }
    var tags by rememberRetained { mutableStateOf<Set<String>>(emptySet()) }
    val note: TextFieldState = rememberTextFieldState()
    var photos by rememberRetained { mutableStateOf<List<CragPicked>>(emptyList()) }
    var adding by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var nextKey by rememberRetained { mutableIntStateOf(0) }
    var waterTemp by rememberRetained { mutableStateOf<Int?>(null) }
    val crag = site?.takeIf { it.kind == SiteKind.CRAG || SiteKind.isWater(it.kind) }
    val spot = crag?.takeIf { SiteKind.isWater(it.kind) }

    fun reset() {
        open = false
        tags = emptySet()
        note.clearText()
        photos = emptyList()
        adding = false
        waterTemp = null
    }

    fun post(view: SiteView) {
        val chosen = tags
        val text = note.text.toString()
        val sent = photos.map { it.photo }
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
                ?.takeIf { open }
                ?.let { view ->
                    val water = SiteKind.isWater(view.kind)
                    ReportSheet(
                        subtitle = CragPageTexts.subtitle(view),
                        surface = if (water) persistentListOf() else CragPageTexts.toggles(tags),
                        onTrail = persistentListOf(),
                        note = note,
                        noteCount = TrailReportTexts.noteCount(TrailReportTexts.noteLength(note.text.toString())),
                        noteFits = TrailReportTexts.noteLength(note.text.toString()) <= SiteReportRecord.MAX_NOTE_GRAPHEMES,
                        photos = photos.map { it.choice }.toImmutableList(),
                        posting = flights.isRunning(ReportEvent.Post),
                        title = if (water) SpotPageTexts.question else CragPageTexts.question,
                        surfaceTitle = null,
                        offersRides = false,
                        notice = if (water) SpotPageTexts.notice else CragPageTexts.notice,
                        photosLimit = CragPageTexts.photosLimit,
                        groups = if (water) SpotPageTexts.groups(view.kind, tags) else persistentListOf(),
                        water = if (water) WaterStepper(waterTemp, SpotPageTexts.waterStart(view)) else null,
                    )
                },
        addPhotos = if (adding) AddPhotos(picked = photos.size) else null,
        error = error,
    ) { event ->
        val view = crag ?: return@ReportFields
        when (event) {
            ReportEvent.Open -> if (mayReport) open = true
            ReportEvent.Close -> reset()
            is ReportEvent.Toggle -> if (event.value in SiteCondition.all) tags = SpotPageTexts.toggled(tags, event.value)
            is ReportEvent.WaterTemp ->
                if (SiteKind.isWater(view.kind)) waterTemp = event.tenths?.takeIf { it in SiteReportRecord.WATER_TEMPS }
            is ReportEvent.AddPicked -> {
                val room = ReportPhotoChoice.room(photos.size, SiteReportRecord.MAX_IMAGES)
                photos = photos + event.photos.take(room).map { CragPicked.new("n${nextKey++}", it) }
                adding = false
            }
            is ReportEvent.RemovePhoto -> photos = photos.filterNot { it.key == event.key }
            ReportEvent.OpenAddPhotos -> if (mayReport && open) adding = true
            ReportEvent.CloseAddPhotos,
            ReportEvent.AddTicked -> adding = false
            ReportEvent.Post ->
                when {
                    flights.isRunning(ReportEvent.Post) ||
                        (tags.isEmpty() && photos.isEmpty() && waterTemp == null) ||
                        TrailReportTexts.noteLength(note.text.toString()) > SiteReportRecord.MAX_NOTE_GRAPHEMES -> Unit
                    else -> post(view)
                }
            ReportEvent.DismissError -> error = null
            ReportEvent.OpenStatus -> openStatus()
            // A crag's photos are only ever new ones, and it has no reports list, ride photos or clubs to post as.
            is ReportEvent.TogglePhoto,
            is ReportEvent.ConfirmShare,
            is ReportEvent.PostAs,
            is ReportEvent.OpenPhoto,
            ReportEvent.OpenReports -> Unit
        }
    }
}

/** A photo in a crag report's sheet: what's posted and how it shows. */
private data class CragPicked(val key: String, val photo: ReportPhoto, val choice: ReportPhotoChoice) {
    companion object {
        fun new(key: String, picked: PickedPhoto): CragPicked =
            CragPicked(key, ReportPhoto.New(picked.toNewPhoto()), ReportPhotoChoice(key, null, null, picked = picked.bytes))
    }
}
