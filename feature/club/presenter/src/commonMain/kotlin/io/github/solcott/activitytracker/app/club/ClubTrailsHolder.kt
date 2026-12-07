package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.toNewPhoto
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.ReportPhotoChoice
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.TrailStewardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.ClubTrailsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.TrailUpdateDraft
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

/** The club page's Our trails as the presenter fills [ClubState] with them, and its handler for their events. */
internal class ClubTrails(
    val content: ContentState<ClubTrailGroups>,
    val canPost: Boolean,
    val sheet: TrailStatusSheet?,
    /** Handles an Our trails event; false for any other. */
    val on: (ClubEvent) -> Boolean,
)

/** An update this page posted, laid over the AppView's trails until it lists it, so the row moves at once. */
internal data class PostedUpdate(
    val update: AtUri,
    val subjects: Set<String>,
    val closed: Boolean?,
    val reopensAt: Instant?,
    val notice: String?,
    val tags: List<String>,
    val at: Instant,
    val expiresAt: Instant,
) {
    /** [trail] as this update leaves it, or unchanged when it isn't one of [subjects]. */
    fun applyTo(trail: ClubTrailView): ClubTrailView {
        if (trail.uri.value !in subjects) return trail
        val status = closed?.let {
            StewardStatus(
                if (it) OfficialTrailState.CLOSED else OfficialTrailState.OPEN,
                setAt = at,
                update = update,
                reopensAt = reopensAt.takeIf { _ -> it },
            )
        }
        return trail.copy(
            status = status ?: trail.status,
            notice = notice?.let { TrailNoticeView(update, text = it, postedAt = at, expiresAt = expiresAt) } ?: trail.notice,
            tags = tags.ifEmpty { trail.tags },
            updatedAt = at,
        )
    }
}

/**
 * A steward club's Our trails (clubs/trail-stewards, segments/trail-updates): its trails and segments, closed first, loaded while Our
 * trails is [shown]; for a member who may post (owner, admin or steward), the status sheet on one trail or, from Post to several, on the
 * trails ticked in its picker; posting as the club, turning its trails space on first when it has none, and signing in as the club again
 * first when the member's session as it predates stewards. What was posted shows at once, ahead of the AppView.
 */
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The repositories it works through; one event each.
internal fun rememberClubTrails(
    club: ClubView?,
    shown: Boolean,
    reloadKey: Int,
    navigator: Navigator,
    trailsRepo: ClubTrailRepository,
    clubs: ClubRepository,
    signIn: ClubSignIn,
    flights: SingleFlight,
    clock: Clock,
): ClubTrails {
    val zone = remember { TimeZones.device() }
    val steward = ClubStewardTexts.isActive(club?.stewardship)
    val did = club?.basic?.did?.takeIf { steward }
    val viewer = club?.basic?.viewer
    val canPost = steward && viewer?.member == true && viewer.roles.any(ClubRole.TRAIL_POSTERS::contains)
    val listReload = rememberReload()
    val readable = did?.takeIf { shown }
    val loaded =
        produceRetainedContentState<List<ClubTrailView>>(emptyList(), readable, reloadKey, listReload.key) {
            readable?.let(trailsRepo::trails) ?: emptyFlow()
        }
    var posted by rememberRetained(did) { mutableStateOf<List<PostedUpdate>>(emptyList()) }
    val trails = remember(loaded, posted) { loaded.data.map { trail -> posted.fold(trail) { t, update -> update.applyTo(t) } } }
    val content = remember(trails, loaded) { ContentState(ClubTrailGroups.of(trails, clock.now(), zone), loaded.origin, loaded.status) }

    // The sheet.
    var open by rememberRetained(did) { mutableStateOf(false) }
    var subjects by rememberRetained(did) { mutableStateOf<List<String>>(emptyList()) }
    var picking by rememberRetained(did) { mutableStateOf(false) }
    // Open or Closed as chosen, or null to leave each trail's status as the club last set it (segments/trail-updates).
    var closed by rememberRetained(did) { mutableStateOf<Boolean?>(null) }
    var reopensOn by rememberRetained(did) { mutableStateOf<LocalDate?>(null) }
    val notice = rememberTextFieldState()
    var tags by rememberRetained(did) { mutableStateOf<Set<String>>(emptySet()) }
    var photos by rememberRetained(did) { mutableStateOf<List<Pair<String, NewPhoto>>>(emptyList()) }
    var nextKey by rememberRetained(did) { mutableIntStateOf(0) }
    var needsClubSignIn by rememberRetained(did) { mutableStateOf(false) }
    var sheetError by rememberRetained(did) { mutableStateOf<UiError?>(null) }

    fun close() {
        open = false
        subjects = emptyList()
        picking = false
        closed = null
        reopensOn = null
        notice.clearText()
        tags = emptySet()
        photos = emptyList()
        sheetError = null
    }

    fun post() {
        val clubDid = did ?: return
        val now = clock.now()
        val reopens = reopensOn?.takeIf { closed == true }
        val draft =
            TrailUpdateDraft(
                subjects = subjects.map(::AtUri),
                closed = closed,
                reopensAt = reopens?.atStartOfDayIn(zone),
                notice = notice.text.toString(),
                conditions = TrailStatusSheet.postable(tags),
                photos = photos.map { it.second },
                // Shown through the reopening day, so a trail reopening today still shows closed until then.
                until = reopens?.plus(1, DateTimeUnit.DAY)?.atStartOfDayIn(zone),
            )
        sheetError = null
        flights.launch(TrailStatusEvent.Post) {
            runSuspendCatching {
                if (!trailsRepo.canPost(clubDid)) throw ClubTrailsScopeMissingException(clubDid)
                if (!trailsRepo.hasTrails(clubDid)) clubs.turnOnTrails(clubDid)
                trailsRepo.post(clubDid, draft)
            }
                .onSuccess { uri ->
                    posted =
                        posted +
                            PostedUpdate(
                                update = uri,
                                subjects = draft.subjects.map { it.value }.toSet(),
                                closed = draft.closed,
                                reopensAt = draft.reopensAt,
                                notice = draft.notice.trim().ifEmpty { null },
                                tags = draft.conditions,
                                at = now,
                                expiresAt = ClubTrailRepository.expiryOf(draft.until, now),
                            )
                    needsClubSignIn = false
                    close()
                }
                .onFailure {
                    if (it is ClubTrailsScopeMissingException) needsClubSignIn = true
                    else sheetError = uiErrorOf(UiError.Kind.PostTrailUpdate, it)
                }
        }
    }

    val signInFlow =
        rememberClubSignInFlow(
            did,
            signIn,
            flights,
            onSignedIn = {
                needsClubSignIn = false
                if (open) post()
            },
            onError = { sheetError = it },
        )

    val groups = content.data
    val all = remember(groups) { groups.closed + groups.open }
    val noticeText = notice.text.toString()
    val sheet =
        if (open && did != null) {
            TrailStatusSheet(
                title =
                    if (subjects.size == 1) AppText.written(all.firstOrNull { it.uri == subjects[0] }?.name.orEmpty())
                    else ClubStewardTexts.severalTitle(subjects.size),
                subjects = subjects.toImmutableList(),
                picks = all.map { TrailPick(it.uri, it.name, it.uri in subjects) }.toImmutableList(),
                picking = picking,
                closed = closed,
                reopensOn = reopensOn,
                notice = notice,
                noticeFits = TrailStatusSheet.noticeFits(noticeText),
                surface = TrailStatusSheet.surfaceToggles(tags),
                onTrail = TrailStatusSheet.onTrailToggles(tags),
                photos = photos.map { (key, _) -> ReportPhotoChoice(key, null, null) }.toImmutableList(),
                postedAs =
                    TrailStewardTexts.postedAs(
                        club.basic.displayName,
                        reopensOn?.takeIf { closed == true }?.atStartOfDayIn(zone),
                        clock.now(),
                        zone,
                    ),
                posting = flights.isRunning(TrailStatusEvent.Post) || signInFlow.signingIn,
                needsClubSignIn = needsClubSignIn,
                error = sheetError,
            ) { event ->
                when (event) {
                    TrailStatusEvent.Close -> close()
                    is TrailStatusEvent.SetClosed -> {
                        closed = event.closed
                        if (!event.closed) reopensOn = null
                    }
                    is TrailStatusEvent.SetReopens -> {
                        reopensOn = event.date
                        // A reopening date is a closed trail's.
                        if (event.date != null) closed = true
                    }
                    is TrailStatusEvent.Toggle -> tags = if (event.value in tags) tags - event.value else tags + event.value
                    is TrailStatusEvent.TogglePick ->
                        subjects =
                            if (event.uri in subjects) subjects - event.uri
                            else (subjects + event.uri).take(ClubTrailUpdateRecord.MAX_SUBJECTS)
                    TrailStatusEvent.DonePicking -> if (subjects.isNotEmpty()) picking = false
                    is TrailStatusEvent.AddPicked -> {
                        val room = ClubTrailUpdateRecord.MAX_IMAGES - photos.size
                        photos = photos + event.photos.take(room.coerceAtLeast(0)).map { "new-${nextKey++}" to it.toNewPhoto() }
                    }
                    is TrailStatusEvent.RemovePhoto -> photos = photos.filterNot { it.first == event.key }
                    TrailStatusEvent.Post -> if (needsClubSignIn) signInFlow.start() else post()
                    TrailStatusEvent.SignInAsClub -> signInFlow.start()
                    TrailStatusEvent.DismissError -> sheetError = null
                }
            }
        } else null

    return ClubTrails(content, canPost, sheet) { event ->
        when (event) {
            is ClubEvent.OpenTrail ->
                navigator.goTo(if (event.row.kind == ClubTrailKind.PATH) PathScreen(event.row.uri) else SegmentScreen(event.row.uri))
            is ClubEvent.ChangeTrailStatus ->
                if (canPost) {
                    close()
                    subjects = listOf(event.uri)
                    // The club's own status there, or none: the land manager's isn't the club's to post again.
                    closed = trails.firstOrNull { it.uri.value == event.uri }?.status?.let { it.state == OfficialTrailState.CLOSED }
                    open = true
                }
            ClubEvent.PostToSeveral ->
                if (canPost) {
                    close()
                    picking = true
                    open = true
                }
            ClubEvent.RetryTrails -> listReload.retry()
            else -> return@ClubTrails false
        }
        true
    }
}
