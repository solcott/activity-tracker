package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import io.github.solcott.activitytracker.lexicon.app.canPostTrailUpdates
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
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
    val canPost = steward && club?.basic?.canPostTrailUpdates == true
    val listReload = rememberReload()
    val readable = did?.takeIf { shown }
    val loaded =
        produceRetainedContentState<List<ClubTrailView>>(emptyList(), readable, reloadKey, listReload.key) {
            readable?.let(trailsRepo::trails) ?: emptyFlow()
        }
    var posted by rememberRetained(did) { mutableStateOf<List<PostedUpdate>>(emptyList()) }
    val trails = remember(loaded, posted) { loaded.data.map { trail -> posted.fold(trail) { t, update -> update.applyTo(t) } } }
    val content = remember(trails, loaded) { loaded.mapContent { ClubTrailGroups.of(trails, clock.now(), zone) } }

    // The sheet.
    var subjects by rememberRetained(did) { mutableStateOf<List<String>>(emptyList()) }
    var picking by rememberRetained(did) { mutableStateOf(false) }
    val draft =
        rememberTrailStatusDraft(
            did,
            clubs,
            trailsRepo,
            signIn,
            flights,
            subjects = { subjects.map(::AtUri) },
            conditions = { TrailStatusSheet.postable(it) },
            afterPost = { update, uri ->
                val now = clock.now()
                posted =
                    posted +
                        PostedUpdate(
                            update = uri,
                            subjects = update.subjects.map { it.value }.toSet(),
                            closed = update.closed,
                            reopensAt = update.reopensAt,
                            notice = update.notice.trim().ifEmpty { null },
                            tags = update.conditions,
                            at = now,
                            expiresAt = ClubTrailRepository.expiryOf(update.until, now),
                        )
            },
            onClose = {
                subjects = emptyList()
                picking = false
            },
        )

    val groups = content.data
    val all = remember(groups) { groups.closed + groups.open }
    val sheet =
        if (draft.open && did != null) {
            TrailStatusSheet(
                title =
                    if (subjects.size == 1) AppText.written(all.firstOrNull { it.uri == subjects[0] }?.name.orEmpty())
                    else ClubStewardTexts.severalTitle(subjects.size),
                subjects = subjects.toImmutableList(),
                picks = all.map { TrailPick(it.uri, it.name, it.uri in subjects) }.toImmutableList(),
                picking = picking,
                closed = draft.closed,
                reopensOn = draft.reopensOn,
                notice = draft.notice,
                noticeFits = TrailStatusSheet.noticeFits(draft.notice.text.toString()),
                surface = TrailStatusSheet.surfaceToggles(draft.tags),
                onTrail = TrailStatusSheet.onTrailToggles(draft.tags),
                photos = draft.photoChoices,
                postedAs = draft.postedAs(club.basic.displayName, clock.now()),
                posting = draft.posting,
                needsClubSignIn = draft.needsClubSignIn,
                error = draft.error,
            ) { event ->
                if (!draft.onEvent(event)) {
                    when (event) {
                        is TrailStatusEvent.TogglePick ->
                            subjects =
                                if (event.uri in subjects) subjects - event.uri
                                else (subjects + event.uri).take(ClubTrailUpdateRecord.MAX_SUBJECTS)
                        TrailStatusEvent.DonePicking -> if (subjects.isNotEmpty()) picking = false
                        else -> Unit
                    }
                }
            }
        } else null

    return ClubTrails(content, canPost, sheet) { event ->
        when (event) {
            is ClubEvent.OpenTrail ->
                navigator.goTo(if (event.row.kind == ClubTrailKind.PATH) PathScreen(event.row.uri) else SegmentScreen(event.row.uri))
            is ClubEvent.ChangeTrailStatus ->
                if (canPost) {
                    draft.close()
                    subjects = listOf(event.uri)
                    // The club's own status there, or none: the land manager's isn't the club's to post again.
                    draft.closed = trails.firstOrNull { it.uri.value == event.uri }?.status?.let { it.state == OfficialTrailState.CLOSED }
                    draft.open = true
                }
            ClubEvent.PostToSeveral ->
                if (canPost) {
                    draft.close()
                    picking = true
                    draft.open = true
                }
            ClubEvent.RetryTrails -> listReload.retry()
            else -> return@ClubTrails false
        }
        true
    }
}
