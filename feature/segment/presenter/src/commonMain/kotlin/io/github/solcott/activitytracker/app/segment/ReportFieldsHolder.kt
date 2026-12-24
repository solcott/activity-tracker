package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoReminder
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.photoCid
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.segments.ReportPhoto
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailReportRecord
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.onTrail
import io.github.solcott.activitytracker.lexicon.app.surface
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * [segment]'s trail reports as its page shows them (segments/trail-reports), with the sink for every [ReportEvent]: the Conditions card,
 * the report sheet, adding photos (new ones, or the viewer's own from [efforts]' activities), the share question and the post. The viewer's
 * own reports show through [reports]' overlay on the host's read, so [segment] is already the segment as they changed it. [goTo] opens the
 * reports list and the photo viewer.
 */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod", "LongParameterList") // An event per action on the sheet and the photos.
fun rememberReportFields(
    segment: SegmentView?,
    efforts: ImmutableList<EffortView>,
    reports: TrailReports,
    feed: FeedRepository,
    clubs: ClubRepository,
    clock: Clock,
    mentions: OwnTextMentions,
    reminder: PhotoReminder = PhotoReminder.Off,
    goTo: (Screen) -> Unit,
): ReportFields {
    val flights = rememberSingleFlight()
    val zone = remember { TimeZones.device() }
    val draft = rememberReportDraft(TrailReportRecord.MAX_IMAGES, TrailReportRecord.MAX_NOTE_GRAPHEMES, mentions)
    var ticked by rememberRetained { mutableStateOf<Set<String>>(emptySet()) }
    var confirming by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // The organizations the viewer may post for (clubs/trail-stewards), read once the sheet first opens; none until then or on a failure.
    var postAsChoices by rememberRetained { mutableStateOf<ImmutableList<PostAsClub>?>(null) }
    var asClub by rememberRetained { mutableStateOf<String?>(null) }
    LaunchedEffect(draft.open) {
        if (draft.open && postAsChoices == null) runSuspendCatching { clubs.myClubs() }.onSuccess { postAsChoices = PostAsClub.choices(it) }
    }
    val rides = rememberRides(draft.adding, efforts, feed)

    fun reset() {
        draft.reset()
        ticked = emptySet()
        confirming = false
        asClub = null
    }

    fun post(view: SegmentView) {
        val chosen = draft.tags
        val text = draft.mentions.savedOver(null)
        val sent = draft.photos.map { it.photo }
        val club = asClub?.takeIf { did -> postAsChoices.orEmpty().any { it.did == did } }?.let(::Did)
        error = null
        flights.launchAction(ReportEvent.Post, UiError.Kind.PostTrailReport, onError = { error = it }) {
            reports.post(StrongRef(view.uri, view.cid), chosen, text, sent, club)
            reset()
        }
    }

    val full = draft.photos.size + ticked.size >= TrailReportRecord.MAX_IMAGES
    val shownRides = rides.map { ride ->
        RidePhotos(
            ride.title,
            ride.visibility,
            ride.picks
                .map {
                    RidePhoto(
                        it.key,
                        it.choice.url.orEmpty(),
                        it.choice.alt,
                        selected = it.key in ticked,
                        enabled = it.key in ticked || !full,
                    )
                }
                .toImmutableList(),
        )
    }

    return ReportFields(
        card = remember(segment, reports.self) { TrailReportTexts.card(segment, clock.now(), zone, canWrite = true) },
        sheet =
            segment
                ?.takeIf { draft.open }
                ?.let { view ->
                    ReportSheet(
                        subtitle = TrailReportTexts.subtitle(view, clock.now(), zone),
                        surface = TrailReportTexts.toggles(TrailCondition.surface, draft.tags),
                        onTrail = TrailReportTexts.toggles(TrailCondition.onTrail, draft.tags),
                        note = draft.note,
                        noteCount = draft.noteCount,
                        noteFits = draft.noteFits,
                        photos = draft.photos.map { it.choice }.toImmutableList(),
                        descriptions = draft.describer.state(reminder),
                        posting = flights.isRunning(ReportEvent.Post),
                        clubs = postAsChoices ?: persistentListOf(),
                        asClub = asClub,
                        mentions = mentions.state(draft.mentions),
                    )
                },
        addPhotos =
            if (draft.adding)
                AddPhotos(shownRides.toImmutableList(), draft.photos.size + ticked.size, loading = rides.isEmpty() && efforts.isNotEmpty())
            else null,
        confirmingShare = confirming,
        error = error,
    ) { event ->
        val view = segment ?: return@ReportFields
        when (event) {
            ReportEvent.Open -> if (view.viewer?.canReportConditions == true) draft.open = true
            ReportEvent.Close -> reset()
            is ReportEvent.Toggle ->
                if (event.value in TrailCondition.all) {
                    draft.tags = if (event.value in draft.tags) draft.tags - event.value else draft.tags + event.value
                }
            is ReportEvent.AddPicked -> draft.addPicked(event.photos)
            is ReportEvent.RemovePhoto -> draft.removePhoto(event.key)
            ReportEvent.OpenAddPhotos -> {
                if (view.viewer?.canReportConditions != true) return@ReportFields
                draft.open = true
                draft.adding = true
                ticked = emptySet()
            }
            is ReportEvent.TogglePhoto ->
                ticked =
                    when {
                        event.key in ticked -> ticked - event.key
                        draft.photos.size + ticked.size < TrailReportRecord.MAX_IMAGES -> ticked + event.key
                        else -> ticked
                    }
            ReportEvent.AddTicked -> {
                val chosen = rides.flatMap { it.picks }.filter { it.key in ticked && draft.photos.none { p -> p.key == it.key } }
                draft.photos = (draft.photos + chosen).take(TrailReportRecord.MAX_IMAGES)
                draft.adding = false
                ticked = emptySet()
            }
            ReportEvent.CloseAddPhotos -> {
                draft.adding = false
                ticked = emptySet()
            }
            ReportEvent.Post ->
                when {
                    flights.isRunning(ReportEvent.Post) || !draft.postable() -> Unit
                    // A public copy of a photo from a ride that isn't public is asked about every time (segments/trail-reports).
                    draft.photos.any { it.choice.fromNonPublic } -> confirming = true
                    else -> post(view)
                }
            is ReportEvent.ConfirmShare -> {
                confirming = false
                if (event.share) post(view)
            }
            ReportEvent.OpenReports -> goTo(TrailReportsScreen(view.uri.value, view.currentName))
            is ReportEvent.OpenPhoto -> goTo(TrailPhotosScreen(segment = view.uri.value, start = event.index))
            ReportEvent.DismissError -> error = null
            ReportEvent.OpenStatus -> Unit
            is ReportEvent.WaterTemp -> Unit
            is ReportEvent.PostAs -> asClub = event.did
        }
    }
}

/** One of the viewer's rides with photos: its [title], [visibility] badge and what each photo posts as. */
internal data class RideSource(val title: AppText, val visibility: AppText, val picks: List<ReportPick>)

/**
 * The viewer's own activities behind [efforts], newest first and at most [RIDES_OFFERED], with their photos, read at once while [adding];
 * each photo keyed by its blob CID and shown from the AppView's view of that blob. An activity that fails to load is left out.
 */
@Composable
private fun rememberRides(adding: Boolean, efforts: ImmutableList<EffortView>, feed: FeedRepository): List<RideSource> {
    var rides by rememberRetained { mutableStateOf<List<RideSource>>(emptyList()) }
    val activities = remember(efforts) { efforts.sortedByDescending { it.startedOn }.map { it.activity }.distinct().take(RIDES_OFFERED) }
    LaunchedEffect(adding, activities) {
        if (!adding) return@LaunchedEffect
        rides =
            coroutineScope {
                activities.map { uri -> async { runSuspendCatching { feed.activity(uri) }.getOrNull()?.let(::rideOf) } }.awaitAll()
            }
                .filterNotNull()
    }
    return rides
}

/** [activity] as a ride to share photos from, or null when it has none. */
private fun rideOf(activity: ActivityView): RideSource? {
    val images = activity.record.media.orEmpty().filterIsInstance<ActivityMedia.Image>()
    if (images.isEmpty()) return null
    // The AppView may leave out a photo it doesn't serve, so its views are matched by blob CID, never by position.
    val urls = activity.media.orEmpty().filterIsInstance<ActivityMediaView.Image>().associate { photoCid(it.fullsize) to it.fullsize }
    val visibility = activity.visibilityOrPublic
    val title = activity.record.title?.takeIf { it.isNotBlank() }?.let { AppText.written(it) } ?: AppText.written(activity.record.sport)
    return RideSource(
        title = title,
        visibility = VisibilityTexts.badge(visibility) ?: AppText.named("visibility_public"),
        picks =
            images.map { image ->
                val key = image.image.ref.link
                val shared = ReportPhoto.Shared(image, visibility)
                ReportPick(key, shared, ReportPhotoChoice(key, urls[key] ?: HeldPhotos.url(key), image.alt, shared.fromNonPublic))
            },
    )
}

/** How many of the viewer's latest rides on the segment the photo picker offers. */
private const val RIDES_OFFERED = 10
