package io.github.solcott.activitytracker.appview.moderation

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ModerationAccessLog
import io.github.solcott.activitytracker.appview.api.Subject
import io.github.solcott.activitytracker.appview.api.Views
import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.appview.api.admittedComments
import io.github.solcott.activitytracker.appview.api.commentTier
import io.github.solcott.activitytracker.appview.api.commentViews
import io.github.solcott.activitytracker.appview.api.notFound
import io.github.solcott.activitytracker.appview.boundedCache
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetModerationRole
import io.github.solcott.activitytracker.lexicon.app.GetSubject
import io.github.solcott.activitytracker.lexicon.app.MODERATOR_ROLES
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * `moderation/private-subjects`: serves moderators a reported activity or comment as the AppView indexed it, at any visibility, read as its
 * athlete (so no block between them hides it) with photo links signed for the moderator. The caller must be on the labeler's team as a
 * moderator or admin ([roles]). A Public subject that shows nothing beyond what a public viewer sees needs nothing more; any other (a
 * non-public one, or a public activity with details or gear in a narrower tier) only while Ozone has an open report or review on it or its
 * author, and each answer is written to the audit [log]. If Ozone can't be asked, the request is refused.
 */
class ModeratorSubjects(
    private val db: Database,
    private val views: Views,
    private val avatars: AvatarUrls,
    private val ozone: OzoneClient?,
    private val log: ModerationAccessLog,
    clock: Clock = Clock.System,
) {
    private val roles = RoleCache(clock)

    /** [viewer]'s role on the team: `admin`, `moderator`, `triage` or `verifier`; null when not on it. */
    suspend fun role(viewer: Did): GetModerationRole.Output = GetModerationRole.Output(roles.role(viewer.value, requireOzone()))

    suspend fun subject(moderator: Did, uri: AtUri): GetSubject.Output {
        val ozone = requireModerator(moderator)
        val subject = load(uri, moderator) ?: throw notFound()
        if (subject.visibility != Visibility.PUBLIC || subject.holdsPrivate) {
            val report = openReview(ozone, uri.value, subject.author) ?: throw notFound()
            log.record(moderator.value, uri.value, report.toString())
        }
        return subject.output
    }

    /**
     * [holdsPrivate]: [output] shows more than a public viewer sees (details, gear or partners in a narrower tier), so it needs a review
     * too.
     */
    private class Loaded(val author: String, val visibility: String, val output: GetSubject.Output, val holdsPrivate: Boolean = false)

    /**
     * The activity or comment at [uri], at any visibility, as its athlete sees it, with photo links for [moderator]; null if not indexed.
     */
    private suspend fun load(uri: AtUri, moderator: Did): Loaded? = db.tx {
        when (uri.collection) {
            Nsid.FEED_ACTIVITY -> {
                val row = Activities.selectAll().where { Activities.uri eq uri.value }.singleOrNull() ?: return@tx null
                val author = row[Activities.authorDid]
                val view = with(views) { hydrate(listOf(row), Did(author), mediaViewer = moderator) }.single()
                // Anything the athlete's view shows beyond the public one (details, gear, group partners, …) is private, so the whole views
                // are compared, less what differs only by who's looking.
                val holdsPrivate =
                    view.visibilityOrPublic == Visibility.PUBLIC &&
                        with(views) { hydrate(listOf(row), viewer = null, mediaViewer = moderator) }.single().sansViewer() !=
                            view.sansViewer()
                Loaded(author, view.visibilityOrPublic, GetSubject.Output(view.visibilityOrPublic, activity = view), holdsPrivate)
            }
            Nsid.FEED_COMMENT -> {
                val row = admittedComments(Subject.ACTIVITY).selectAll().where { Comments.uri eq uri.value }.firstOrNull() ?: return@tx null
                // Graded as viewers are served it, so a reply under a narrower root needs a report too.
                val visibility = commentTier(row, Subject.ACTIVITY)
                // Its likes as anyone is shown them: the moderator is not its audience.
                val view = commentViews(listOf(row), Subject.ACTIVITY, viewer = null, row[Activities.authorDid], avatars).single()
                Loaded(row[Comments.authorDid], visibility, GetSubject.Output(visibility, comment = view))
            }
            else -> null
        }
    }

    /** The id of an open report or review on [uri] or on [author]'s account, from Ozone; null when there's none. */
    private suspend fun openReview(ozone: OzoneClient, uri: String, author: String): Long? =
        (ozone.statuses(uri) + ozone.statuses(author)).firstOrNull { it.reviewState in OzoneClient.OPEN_REVIEW }?.id

    /** Ozone, once [moderator] is on its team as a moderator or admin. */
    private suspend fun requireModerator(moderator: Did): OzoneClient {
        val ozone = requireOzone()
        if (roles.role(moderator.value, ozone) !in GetModerationRole.MODERATOR_ROLES) {
            throw XrpcError(HttpStatusCode.Forbidden.value, "NotModerator", "Only the labeler's moderators and admins may open subjects")
        }
        return ozone
    }

    private fun requireOzone(): OzoneClient =
        ozone ?: throw XrpcError(HttpStatusCode.ServiceUnavailable.value, "LabelerUnavailable", "No labeler team is configured")

    private fun notFound() = notFound("No such subject under review")

    /** Team roles from `listMembers`, read at most every [ttl]: one entry, loaded under [mutex] so concurrent calls read the team once. */
    private class RoleCache(clock: Clock, ttl: Duration = 5.minutes) {
        private val mutex = Mutex()
        private val team = boundedCache<Unit, Map<String, String>>(1, ttl, clock)

        suspend fun role(did: String, ozone: OzoneClient): String? = mutex.withLock {
            val roles =
                team.getIfPresent(Unit)
                    ?: ozone
                        .members()
                        .filter { it.disabled != true }
                        .associate { it.did to it.role.substringAfter("#role").lowercase() }
                        .also { team.put(Unit, it) }
            roles[did]
        }
    }
}

/**
 * This view less what depends only on who's looking without being private: their own like, and the counts, which take in likes and comments
 * only some viewers may see without showing any of them; and which names in its description, whose words everyone reads, are links for them
 * (feed/mentions).
 */
private fun ActivityView.sansViewer() = copy(viewer = null, likeCount = 0, commentCount = 0, descriptionFacets = null)
