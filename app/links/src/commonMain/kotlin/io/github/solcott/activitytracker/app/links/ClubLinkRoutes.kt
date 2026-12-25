package io.github.solcott.activitytracker.app.links

import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleScreen
import io.github.solcott.activitytracker.app.club.ClubReviewScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubSettingsScreen
import io.github.solcott.activitytracker.app.club.ClubTab
import io.github.solcott.activitytracker.app.club.ClubThreadScreen
import io.github.solcott.activitytracker.app.club.EditClubProfileScreen
import io.github.solcott.activitytracker.app.club.RaceBoardScreen
import io.github.solcott.activitytracker.app.club.StewardshipApplicationScreen
import io.github.solcott.activitytracker.app.goals.ClubGoalScreen
import io.github.solcott.activitytracker.app.goals.NewClubGoalScreen
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsScreen
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.isDid

/** The paths under `/club/{DID or handle}`, as [AppLinkRoutes] reads them. */
internal object ClubLinkRoutes {
    /**
     * A club's page, on About or as it opens for the viewer, or a page over it: Invite people, Manage club, Edit profile over Manage club
     * (clubs/club-page), or one of its discussion threads by its author and record key (clubs/club-discussions), at one of its comments or
     * not. The pages over a club are given its DID, which most of them need; for a handle that won't resolve, the club's page opens alone
     * and says so.
     */
    suspend fun plan(rest: List<String>, resolve: suspend (String) -> String?): LinkPlan? {
        val named = rest.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val did = if (named.isDid()) named else resolve(named)
        val club = did ?: named
        val tail = rest.drop(1)
        val stack =
            when {
                tail.size >= THREAD_PARTS && tail[0] == CLUB_THREAD -> threadPages(club, tail, resolve)
                tail.size == EVENT_PARTS && tail[0] == CLUB_EVENT && tail[1].isNotBlank() ->
                    listOf(ClubScreen(club), ClubEventScreen(club, tail[1]))
                // A race's board over its event (segments/race-boards).
                tail.size == EVENT_PARTS + 1 && tail[0] == CLUB_EVENT && tail[1].isNotBlank() && tail[2] == RACE_RESULTS ->
                    listOf(ClubScreen(club), ClubEventScreen(club, tail[1]), RaceBoardScreen(club, tail[1]))
                tail.firstOrNull() == CLUB_GOAL -> clubGoal(club, tail.drop(1))
                else -> clubPage(club, tail)
            }
        return stack?.let { LinkPlan(LinkTab.Clubs, if (did == null) listOf(ClubScreen(club)) else it) }
    }

    /** A thread's page over its club, at one comment in it (feed/comments) when the path goes on to name one. */
    private suspend fun threadPages(club: String, tail: List<String>, resolve: suspend (String) -> String?): List<Screen>? {
        val inThread = tail.drop(THREAD_PARTS)
        val comment = if (inThread.isEmpty()) null else AppLinkRoutes.commentIn(inThread) ?: return null
        return clubThread(club, tail[1], tail[2], resolve)?.let { listOf(ClubScreen(club), it.copy(comment = comment)) }
    }

    /** A club goal's page over its club (goals/club-goals), Change over it, or the new club goal form. */
    @Suppress("ReturnCount") // A path that doesn't match returns null as soon as it shows.
    private fun clubGoal(club: String, tail: List<String>): List<Screen>? {
        val clubPage = ClubScreen(club)
        if (tail == listOf(AppLinkRoutes.NEW)) return listOf(clubPage, NewClubGoalScreen(club))
        val rkey = tail.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val uri = AtUri.parseOrNull("at://$club/${Nsid.CLUB_GOAL}/$rkey")?.takeIf { it.rkey == rkey }?.value ?: return null
        return when (tail.drop(1)) {
            emptyList<String>() -> listOf(clubPage, ClubGoalScreen(uri))
            listOf(AppLinkRoutes.EDIT) -> listOf(clubPage, ClubGoalScreen(uri), NewClubGoalScreen(club, uri))
            else -> null
        }
    }

    /** A thread's page; by an author whose handle won't resolve it keeps the handle, and the page says the thread wasn't found. */
    private suspend fun clubThread(
        club: String,
        author: String,
        rkey: String,
        resolve: suspend (String) -> String?,
    ): ClubThreadScreen? {
        if (author.isBlank() || rkey.isBlank()) return null
        val by = if (author.isDid()) author else resolve(author) ?: author
        return AtUri.parseOrNull("at://$by/${Nsid.CLUB_THREAD}/$rkey")?.takeIf { it.rkey == rkey }?.let { ClubThreadScreen(club, it.value) }
    }

    private fun clubPage(club: String, tail: List<String>): List<Screen>? =
        when (tail) {
            emptyList<String>() -> listOf(ClubScreen(club))
            listOf(CLUB_ABOUT) -> listOf(ClubScreen(club, ClubTab.About))
            listOf(CLUB_INVITE) -> listOf(ClubScreen(club), ClubInvitePeopleScreen(club))
            listOf(CLUB_SETTINGS) -> listOf(ClubScreen(club), ClubSettingsScreen(club))
            listOf(CLUB_SETTINGS, CLUB_PROFILE) -> listOf(ClubScreen(club), ClubSettingsScreen(club), EditClubProfileScreen(club))
            listOf(CLUB_SETTINGS, CLUB_REVIEW) -> listOf(ClubScreen(club), ClubSettingsScreen(club), ClubReviewScreen(club))
            listOf(CLUB_SETTINGS, AppLinkRoutes.VERIFIED) ->
                listOf(ClubScreen(club), ClubSettingsScreen(club), VerifiedOrganizationsScreen(club))
            listOf(CLUB_SETTINGS, CLUB_STEWARDSHIP) ->
                listOf(ClubScreen(club), ClubSettingsScreen(club), StewardshipApplicationScreen(club))
            else -> null
        }
}

// The segments after a club, which AppLinkRoutes.linkOf writes too.
internal const val CLUB_ABOUT = "about"
internal const val CLUB_INVITE = "invite"
internal const val CLUB_THREAD = "thread"
internal const val CLUB_EVENT = "event"
internal const val CLUB_GOAL = "goal"
internal const val RACE_RESULTS = "results"
internal const val CLUB_SETTINGS = "settings"
internal const val CLUB_PROFILE = "profile"
internal const val CLUB_REVIEW = "review"
internal const val CLUB_STEWARDSHIP = "stewardship"

/** `thread/{author}/{rkey}` after a club. */
private const val THREAD_PARTS = 3
/** `event/{rkey}` after a club. */
private const val EVENT_PARTS = 2
