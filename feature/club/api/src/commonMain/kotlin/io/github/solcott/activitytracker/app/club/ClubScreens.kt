package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

// Clubs (clubs/club-page): the Clubs tab and a club's page. Their text is chosen in ClubTexts, for the shared and the native UI.

/** The Clubs tab's root: the athlete's clubs. */
@CircuitSerializable(SessionScope::class) data object ClubsHomeScreen : Screen

/** What the Clubs tab lists: the athlete's clubs, their pending invites, and public clubs near where they go. */
@Immutable
data class ClubsHomeContent(
    val clubs: ImmutableList<ClubViewBasic> = persistentListOf(),
    val invites: ImmutableList<ClubInvite> = persistentListOf(),
    /** Up to five, none of them the athlete's own; empty when the app doesn't know where they go. */
    val nearby: ImmutableList<ClubViewBasic> = persistentListOf(),
)

@Immutable
data class ClubsHomeState(
    /**
     * The athlete's own clubs, loaded (ui/content-loading); invites and nearby clubs fill in beside them, and a failure there hides them.
     */
    val content: ContentState<ClubsHomeContent> = ContentState(ClubsHomeContent()),
    val eventSink: (ClubsHomeEvent) -> Unit = {},
) : CircuitUiState {
    /** The listed clubs, typed for Swift (a `ContentState`'s data reaches it erased). */
    val clubs: ImmutableList<ClubViewBasic>
        get() = content.data.clubs

    /** The clubs near the athlete, typed for Swift. */
    val nearby: ImmutableList<ClubViewBasic>
        get() = content.data.nearby

    /** "2 invites" for the Invites row, or null with none pending, when the row isn't shown. */
    val invitesText: AppText?
        get() = content.data.invites.size.takeIf { it > 0 }?.let { AppText.count("clubs_invites", it) }

    /** With no clubs and no invites, search and Create lead, under one line on what clubs are. */
    val isNew: Boolean
        get() = content.data.clubs.isEmpty() && content.data.invites.isEmpty()
}

sealed interface ClubsHomeEvent {
    /** Opens [club]'s page. */
    data class Open(val club: String) : ClubsHomeEvent

    data object OpenInvites : ClubsHomeEvent

    data object Search : ClubsHomeEvent

    data object Create : ClubsHomeEvent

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

    /** The header's cover and home-area map, or null for a plain header (design D9). */
    val mosaic: ClubMosaic?
        get() = content.data?.let { ClubMosaic.of(it.cover, it.homeArea) }

    /** What the page says instead of a club the AppView can't read in full, or null for a club it can. */
    val accessNote: AppText?
        get() = content.data?.let { ClubTexts.accessNote(it.basic) }
}

sealed interface ClubEvent {
    data object Back : ClubEvent

    data object Retry : ClubEvent
}
