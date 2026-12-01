package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

// Clubs (clubs/club-page): the Clubs tab and a club's page. Their text is chosen in ClubTexts, for the shared and the native UI.

/** The Clubs tab's root: the athlete's clubs. */
@CircuitSerializable(SessionScope::class) data object ClubsHomeScreen : Screen

/** What the Clubs tab lists. */
@Immutable data class ClubsHomeContent(val clubs: ImmutableList<ClubViewBasic> = persistentListOf())

@Immutable
data class ClubsHomeState(
    /** The athlete's own clubs, loaded (ui/content-loading). */
    val content: ContentState<ClubsHomeContent> = ContentState(ClubsHomeContent()),
    val eventSink: (ClubsHomeEvent) -> Unit = {},
) : CircuitUiState {
    /** The listed clubs, typed for Swift (a `ContentState`'s data reaches it erased). */
    val clubs: ImmutableList<ClubViewBasic>
        get() = content.data.clubs
}

sealed interface ClubsHomeEvent {
    /** Opens [club]'s page. */
    data class Open(val club: String) : ClubsHomeEvent

    data object Retry : ClubsHomeEvent
}

/** A club's page. [club] is its DID or handle. */
@CircuitSerializable(SessionScope::class) data class ClubScreen(val club: String) : Screen

@Immutable
data class ClubState(
    val club: String,
    /** The club as the viewer may see it, loaded (ui/content-loading); null until it is. */
    val content: ContentState<ClubView?> = ContentState(null),
    val eventSink: (ClubEvent) -> Unit = {},
) : CircuitUiState {
    /** The loaded club, typed for Swift. */
    val view: ClubView?
        get() = content.data

    /** What the club says about itself; a getter, since Swift export drops a member named `description`. */
    val about: String?
        get() = content.data?.description?.takeIf { it.isNotBlank() }

    /** Its rules, typed for Swift; empty when the viewer may not read them. */
    val rules: ImmutableList<ClubRuleView>
        get() = content.data?.rules.orEmpty().toImmutableList()

    /** What the page says instead of a club the AppView can't read in full, or null for a club it can. */
    val accessNote: AppText?
        get() = content.data?.let { ClubTexts.accessNote(it.basic) }
}

sealed interface ClubEvent {
    data object Back : ClubEvent

    data object Retry : ClubEvent
}

/** What club screens say, chosen here for the shared and the native UI (dev/shared-display-text). */
object ClubTexts {
    /** The club's sports, joined ("Ride and Run"), or null for a club with none. */
    fun sports(club: ClubViewBasic): AppText? =
        AppText.joined(club.sports.map { AppText.Named("segment_sport_$it", fallback = AppText.written(it)) })

    /** "37 members". */
    fun members(club: ClubViewBasic): AppText = AppText.count("club_members", club.memberCount)

    /** Where the club is based, as it names it, or null. */
    fun place(club: ClubViewBasic): AppText? = club.homeLocation?.name?.takeIf { it.isNotBlank() }?.let(AppText::written)

    /** The sports and the place on one line ("Ride · Draper, Utah"), or null with neither. */
    fun summary(club: ClubViewBasic): AppText? =
        listOfNotNull(sports(club), place(club)).reduceOrNull { first, next -> AppText.named("club_summary_pair", first, next) }

    /** The viewer's role label, the highest they hold that's shown (Owner, Admin, Moderator), or null for a member. */
    fun role(club: ClubViewBasic): AppText? {
        val roles = club.viewer?.roles.orEmpty()
        val shown = listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR).firstOrNull { it in roles }
        return shown?.let { AppText.named("club_role_$it") }
    }

    /** How to join: "Anyone can join", "Approve requests" or "Invite only" (an unknown policy reads as invite only). */
    fun joinPolicy(club: ClubViewBasic): AppText =
        AppText.named(
            when (club.joinPolicy) {
                JoinPolicy.OPEN -> "club_join_open"
                JoinPolicy.APPROVAL -> "club_join_approval"
                else -> "club_join_invite"
            },
        )

    /** The visibility badge for a club that isn't public, or null. */
    fun visibility(club: ClubViewBasic): AppText? =
        when (club.visibility) {
            ClubVisibility.UNLISTED -> AppText.named("club_visibility_unlisted")
            ClubVisibility.PRIVATE -> AppText.named("club_visibility_private")
            else -> null
        }

    /** A club the AppView reads only in part: its members aren't shared, or nothing is (design D4). */
    fun accessNote(club: ClubViewBasic): AppText? =
        when (club.access) {
            ClubAccess.FULL -> null
            ClubAccess.LIMITED -> AppText.named("club_access_limited")
            else -> AppText.named("club_access_unavailable")
        }
}
