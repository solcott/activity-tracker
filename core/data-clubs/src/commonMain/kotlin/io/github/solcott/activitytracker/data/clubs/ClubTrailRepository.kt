package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.GetClubTrails
import io.github.solcott.activitytracker.lexicon.app.MAX_LIFETIME
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * One trail update as the status sheet holds it (segments/trail-updates): [closed] null leaves the status as the club last set it,
 * [reopensAt] only with closed, [until] when it stops showing (capped at [ClubTrailUpdateRecord.MAX_LIFETIME] from posting), and up to four
 * [photos], already re-encoded without their metadata. A scheduled update carries [startsAt] and [endsAt]: its status applies only between
 * them, and [reopensAt] is left out, the end saying when it reopens.
 */
data class TrailUpdateDraft(
    val subjects: List<AtUri>,
    val closed: Boolean? = null,
    val reopensAt: Instant? = null,
    val notice: String = "",
    /** `feed.trailReport#conditions` tags. */
    val conditions: List<String> = emptyList(),
    val photos: List<NewPhoto> = emptyList(),
    val until: Instant? = null,
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
)

/** [club]'s trails space (segments/trail-updates), key `self`: the club's trail updates, which anyone may read. */
fun clubTrailsSpace(club: Did): SpaceUri = SpaceUri.of(club, Nsid.SPACE_CLUB_TRAILS, "self")

/**
 * A steward club's trails (clubs/trail-stewards, segments/trail-updates):
 * - from the AppView, every trail and segment the club looks after with its status ([trails]);
 * - as the club, through the athlete's session as it ([GroupSessions]), an update to one or several of them ([post]), refused up front when
 *   that session's grant predates stewards ([ClubTrailsScopeMissingException]). Direct, not queued: a failure shows.
 */
@SingleIn(SessionScope::class)
@Inject
class ClubTrailRepository(private val clients: SessionClients, private val sessions: GroupSessions, private val clock: Clock) {
    /**
     * Every trail and segment [club] looks after, closed first, then by name, and a race organizer's course segments under their race (rows
     * with `race`); `NotSteward` while it is neither an approved steward nor holds a course grant it could list. With [noneWhenNotSteward]
     * (a race organizer's club, which may hold no grant yet) that answer reads as no trails.
     */
    fun trails(club: Did, noneWhenNotSteward: Boolean = false): Flow<Outcome<List<ClubTrailView>>> = outcomeFlow {
        try {
            clients.appView.query(GetClubTrails.method, GetClubTrails.Params(club)).trails
        } catch (e: XrpcException) {
            if (noneWhenNotSteward && e.error == NOT_STEWARD) emptyList() else throw e
        }
    }

    /**
     * [club]'s latest trail updates (clubs/organization-accounts): its trails and segments that have one, newest first, at most [limit]; an
     * organization's page shows its linked club's. Fails with `NotSteward` while the club isn't an approved steward.
     */
    suspend fun latestUpdates(club: Did, limit: Int): List<ClubTrailView> =
        clients.appView
            .query(GetClubTrails.method, GetClubTrails.Params(club))
            .trails
            .filter { it.updatedAt != null }
            .sortedByDescending { it.updatedAt }
            .take(limit)

    /**
     * Whether [club] has its trails space, asked as the club at its own host: the athlete's PDS would want a read grant for the club's
     * space that only the club's session holds, and refuse the athlete's own as a missing scope.
     */
    suspend fun hasTrails(club: Did): Boolean = sessions.asClub(club) { it.getSpace(clubTrailsSpace(club)) } != null

    /**
     * Whether the athlete's session as [club] may write its trail updates (the widened club scope): without one, or with one granted before
     * stewards, posting asks them to sign in as the club again.
     */
    suspend fun canPost(club: Did): Boolean =
        sessions.scope(club)?.let { AppSpaceScopes.canWrite(it, Nsid.SPACE_CLUB_TRAILS, Nsid.CLUB_TRAIL_UPDATE) } ?: false

    /** Posts [draft] as [club]: its photos uploaded as the club first, then one update naming every subject. Returns its URI. */
    suspend fun post(club: Did, draft: TrailUpdateDraft): AtUri {
        if (!canPost(club)) throw ClubTrailsScopeMissingException(club)
        val now = clock.now()
        val images =
            draft.photos.take(ClubTrailUpdateRecord.MAX_IMAGES).map { photo ->
                ActivityMedia.Image(
                    image = sessions.call(club) { it.uploadBlob(photo.bytes, photo.mimeType) },
                    aspectRatio = AspectRatio(photo.width.coerceAtLeast(1), height = photo.height.coerceAtLeast(1)),
                )
            }
        val closed = draft.closed
        val record =
            ClubTrailUpdateRecord(
                subjects = draft.subjects.distinct().take(ClubTrailUpdateRecord.MAX_SUBJECTS),
                expiresAt = expiryOf(draft.until, now),
                createdAt = now,
                status = closed?.let { if (it) OfficialTrailState.CLOSED else OfficialTrailState.OPEN },
                reopensAt = draft.reopensAt?.takeIf { closed == true && draft.endsAt == null },
                startsAt = draft.startsAt,
                endsAt = draft.endsAt,
                notice =
                    ActivityRecord.clampText(draft.notice.trim(), ClubTrailUpdateRecord.MAX_NOTICE_GRAPHEMES).takeIf { it.isNotEmpty() },
                images = images,
                conditions = draft.conditions.distinct().take(ClubTrailUpdateRecord.MAX_CONDITIONS),
            )
        val rkey = Tid.next(clock)
        sessions.asClub(club) {
            it.putRecord(
                clubTrailsSpace(club),
                Nsid.CLUB_TRAIL_UPDATE,
                rkey,
                AtJson.encodeToJsonElement(ClubTrailUpdateRecord.serializer(), record),
            )
        }
        return AtUri.of(club, Nsid.CLUB_TRAIL_UPDATE, rkey)
    }

    companion object {
        private const val NOT_STEWARD = "NotSteward"

        /** How far ahead a scheduled status may start: later, the AppView reads it as setting no status (segments/trail-updates). */
        val SCHEDULE_AHEAD: Duration = 90.days

        /** When an update posted [now] stops showing: [until], held between now and [ClubTrailUpdateRecord.MAX_LIFETIME] from now. */
        fun expiryOf(until: Instant?, now: Instant): Instant {
            val latest = now + ClubTrailUpdateRecord.MAX_LIFETIME
            return until?.coerceIn(now, latest) ?: latest
        }
    }
}
