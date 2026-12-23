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
import io.github.solcott.activitytracker.app.edit.PhotoReminder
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
import io.github.solcott.activitytracker.lexicon.app.ClubTrailRace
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
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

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
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
) {
    /** Whether [served] already counts this update, or one posted since: from then on what the AppView says of the trail stands. */
    fun isIn(served: ClubTrailView): Boolean =
        served.status?.update == update || served.notice?.update == update || served.updatedAt.let { it != null && it >= at }

    /** [trail] as this update leaves it, or unchanged when it isn't one of [subjects]. */
    fun applyTo(trail: ClubTrailView): ClubTrailView {
        if (trail.uri.value !in subjects) return trail
        val status = closed?.let {
            StewardStatus(
                if (it) OfficialTrailState.CLOSED else OfficialTrailState.OPEN,
                setAt = at,
                update = update,
                reopensAt = (endsAt ?: reopensAt).takeIf { _ -> it },
                startsAt = startsAt,
                endsAt = endsAt,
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

/** The span a race closure is kept within (segments/trail-updates): the race window's start to the grant's end, 6 hours after it closes. */
internal data class RaceBounds(val start: Instant, val end: Instant)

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
    reminder: PhotoReminder = PhotoReminder.Off,
): ClubTrails {
    val zone = remember { TimeZones.device() }
    val steward = ClubStewardTexts.isActive(club?.stewardship)
    // A race organizer's club lists its granted races' courses to its organizers (segments/trail-updates).
    val races = club?.basic?.let(ClubStewardTexts::listsRaces) == true
    val did = club?.basic?.did?.takeIf { steward || races }
    val canPost = (steward || races) && club?.basic?.canPostTrailUpdates == true
    val listReload = rememberReload()
    val readable = did?.takeIf { shown }
    val loaded =
        produceRetainedContentState<List<ClubTrailView>>(emptyList(), readable, reloadKey, listReload.key) {
            readable?.let { trailsRepo.trails(it, noneWhenNotSteward = !steward) } ?: emptyFlow()
        }
    var posted by rememberRetained(did) { mutableStateOf<List<PostedUpdate>>(emptyList()) }
    val trails =
        remember(loaded, posted) {
            loaded.data.map { trail -> posted.filterNot { it.isIn(trail) }.fold(trail) { t, update -> update.applyTo(t) } }
        }
    val content = remember(trails, loaded) { loaded.mapContent { ClubTrailGroups.of(trails, clock.now(), zone) } }

    // The sheet.
    var subjects by rememberRetained(did) { mutableStateOf<List<String>>(emptyList()) }
    var picking by rememberRetained(did) { mutableStateOf(false) }
    // Schedule (segments/trail-updates): Starts and Ends on the device's clock, and for a race's course the span they're kept within.
    var scheduled by rememberRetained(did) { mutableStateOf(false) }
    var starts by rememberRetained(did) { mutableStateOf<LocalDateTime?>(null) }
    var ends by rememberRetained(did) { mutableStateOf<LocalDateTime?>(null) }
    var raceBounds by rememberRetained(did) { mutableStateOf<RaceBounds?>(null) }
    var raceName by rememberRetained(did) { mutableStateOf<String?>(null) }

    /** Starts and Ends as instants, a race's kept within its grant's span. */
    fun startsAt(): Instant? = starts?.toInstant(zone)?.let { at -> raceBounds?.let { at.coerceIn(it.start, it.end) } ?: at }

    fun endsAt(): Instant? = ends?.toInstant(zone)?.let { at -> raceBounds?.let { at.coerceIn(it.start, it.end) } ?: at }

    /** Schedule on, with Starts at now (rounded up to the quarter hour) and Ends two hours on, unless set already. */
    fun schedule(on: Boolean) {
        scheduled = on
        if (on && starts == null) {
            val now = clock.now()
            val start = Instant.fromEpochSeconds((now.epochSeconds / QUARTER_HOUR + 1) * QUARTER_HOUR)
            starts = start.toLocalDateTime(zone)
            ends = (start + DEFAULT_SPAN).toLocalDateTime(zone)
        }
    }

    /** Why Starts and Ends keep Post back, or null. */
    fun scheduleHeld(): AppText? {
        val from = startsAt()
        val to = endsAt()
        return when {
            !scheduled || from == null || to == null -> null
            to <= from -> AppText.named("steward_schedule_held")
            from - clock.now() > ClubTrailRepository.SCHEDULE_AHEAD -> AppText.named("steward_schedule_far")
            else -> null
        }
    }

    val draft =
        rememberTrailStatusDraft(
            did,
            clubs,
            trailsRepo,
            signIn,
            flights,
            subjects = { subjects.map(::AtUri) },
            conditions = { TrailStatusSheet.postable(it) },
            schedule = { if (scheduled) TrailSchedule(startsAt(), endsAt()) else null },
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
                            startsAt = update.startsAt,
                            endsAt = update.endsAt,
                        )
            },
            onClose = {
                subjects = emptyList()
                picking = false
                scheduled = false
                starts = null
                ends = null
                raceBounds = null
                raceName = null
            },
        )

    /** Opens the sheet on a race's course [uris], scheduled for its window and kept within its grant's span. */
    fun openForRace(uris: List<String>, race: ClubTrailRace) {
        draft.close()
        subjects = uris
        raceBounds = RaceBounds(race.windowStart, race.grantEnd)
        raceName = race.name
        scheduled = true
        starts = race.windowStart.toLocalDateTime(zone)
        ends = race.windowEnd.toLocalDateTime(zone)
        // A race closes its course by default.
        draft.closed = true
        draft.open = true
    }

    val groups = content.data
    // Post to several picks among the club's own trails; a race's course is posted for from its own heading.
    val all = remember(groups) { groups.closed + groups.open }
    val raced = remember(groups) { groups.races.flatMap { it.rows } }
    val sheet =
        if (draft.open && did != null) {
            TrailStatusSheet(
                title =
                    when {
                        subjects.size == 1 -> AppText.written((all + raced).firstOrNull { it.uri == subjects[0] }?.name.orEmpty())
                        raceName != null -> AppText.written(raceName.orEmpty())
                        else -> ClubStewardTexts.severalTitle(subjects.size)
                    },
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
                descriptions = draft.describer.state(reminder),
                postedAs = draft.postedAs(club.basic.displayName, clock.now()),
                posting = draft.posting,
                needsClubSignIn = draft.needsClubSignIn,
                error = draft.error,
                offersSchedule = true,
                scheduled = scheduled,
                startsOn = starts?.date,
                startsMinute = starts?.let { it.hour * MINUTES + it.minute } ?: 0,
                endsOn = ends?.date,
                endsMinute = ends?.let { it.hour * MINUTES + it.minute } ?: 0,
                scheduleHeld = scheduleHeld(),
                scheduleNote = AppText.named("steward_schedule_race").takeIf { raceBounds != null },
            ) { event ->
                if (!draft.onEvent(event)) {
                    when (event) {
                        is TrailStatusEvent.TogglePick ->
                            subjects =
                                if (event.uri in subjects) subjects - event.uri
                                else (subjects + event.uri).take(ClubTrailUpdateRecord.MAX_SUBJECTS)
                        TrailStatusEvent.DonePicking -> if (subjects.isNotEmpty()) picking = false
                        is TrailStatusEvent.SetScheduled -> schedule(event.scheduled)
                        is TrailStatusEvent.ScheduleDateChanged ->
                            if (event.end) ends = ends?.let { LocalDateTime(event.date, it.time) }
                            else starts = starts?.let { LocalDateTime(event.date, it.time) }
                        is TrailStatusEvent.ScheduleTimeChanged -> {
                            val minute = event.minuteOfDay.coerceIn(0, MINUTES * HOURS - 1)
                            val time = LocalTime(minute / MINUTES, minute % MINUTES)
                            if (event.end) ends = ends?.let { LocalDateTime(it.date, time) }
                            else starts = starts?.let { LocalDateTime(it.date, time) }
                        }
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
                if (canPost && event.race != null) {
                    trails
                        .firstOrNull { it.uri.value == event.uri && it.race?.event?.value == event.race }
                        ?.let { trail -> openForRace(listOf(event.uri), checkNotNull(trail.race)) }
                } else if (canPost) {
                    draft.close()
                    subjects = listOf(event.uri)
                    // The club's own status there, or none: the land manager's isn't the club's to post again.
                    draft.closed = trails.firstOrNull { it.uri.value == event.uri }?.status?.let { it.state == OfficialTrailState.CLOSED }
                    draft.open = true
                }
            is ClubEvent.PostForRace ->
                if (canPost) {
                    val course = trails.filter { it.race?.event?.value == event.event }.sortedBy { it.race?.position ?: Int.MAX_VALUE }
                    course.firstOrNull()?.race?.let { race -> openForRace(course.map { it.uri.value }, race) }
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

private const val MINUTES = 60
private const val HOURS = 24
private const val QUARTER_HOUR = 15 * 60L

/** How long a schedule turned on lasts until the steward moves Ends. */
private val DEFAULT_SPAN = 2.hours
