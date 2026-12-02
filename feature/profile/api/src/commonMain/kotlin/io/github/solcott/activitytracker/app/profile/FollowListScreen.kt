package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.PeopleGroup
import io.github.solcott.activitytracker.app.people.PeopleSections
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.Serializable

@Serializable
enum class FollowListKind {
    /** Athletes who follow the actor. */
    Followers,

    /** Athletes the actor follows. */
    Following,
}

/** Who follows [actor], or who [actor] follows. [actor] is a DID or handle. */
@CircuitSerializable(SessionScope::class) data class FollowListScreen(val actor: String, val kind: FollowListKind) : Screen

@Immutable
data class FollowListState(
    val kind: FollowListKind,
    /** The accounts loaded so far, headed by the actor whose list this is, and how loading them stands (ui/content-loading). */
    val accounts: PagedState<ProfileViewBasic, ProfileViewBasic>,
    /** The athlete's own followers list while they approve followers, so each follower can be removed. */
    val canRemove: Boolean = false,
    /** Followers whose removal is being written. */
    val removing: ImmutableSet<Did> = persistentSetOf(),
    /** Why the last removal or follow from a row failed; the next one clears it. */
    val actionError: UiError? = null,
    /** Each account's follow action (graph/people-lists, Following from a row). */
    val follows: RowFollows = RowFollows(),
    val eventSink: (FollowListEvent) -> Unit,
) : CircuitUiState {
    /**
     * The loaded accounts by their relationship to the viewer (graph/people-lists): Mutual, Follows you, You follow, then Others, each with
     * its count of loaded accounts. Built from what was loaded, so a follow from a row moves no one until the list loads again.
     */
    val sections: ImmutableList<PeopleGroup>
        get() = PeopleSections.followList(accounts.items, follows.viewer)

    /** The actor whose list this is; null until the first page loads. */
    val subject: ProfileViewBasic?
        get() = accounts.meta

    /** What failed when the list can't load. */
    val loadErrorKind: UiError.Kind
        get() =
            when (kind) {
                FollowListKind.Followers -> UiError.Kind.LoadFollowers
                FollowListKind.Following -> UiError.Kind.LoadFollowing
            }

    /** Whether [account]'s removal is being written, while which it can't be asked for again. */
    fun isRemoving(account: ProfileViewBasic): Boolean = account.did in removing
}

/** What the followers and following lists say, chosen here for the shared and the native UI (dev/shared-display-text). */
object FollowListTexts {
    /** The list's title. */
    fun title(kind: FollowListKind): AppText =
        AppText.named(
            when (kind) {
                FollowListKind.Followers -> "follow_list_followers"
                FollowListKind.Following -> "follow_list_following"
            },
        )

    /** The line under the title: whose list it is, by handle; null until the first page says. */
    fun subtitle(subject: ProfileViewBasic?): AppText? = subject?.let { LabelText.handle(it.handle.value) }

    /** A follower's Remove, naming whom: "Remove Bob from your followers". */
    fun remove(account: ProfileViewBasic): AppText = AppText.named("follow_list_remove_account", LabelText.shownName(account))

    /** What the list says when it lists no one. */
    fun empty(kind: FollowListKind): AppText =
        AppText.named(
            when (kind) {
                FollowListKind.Followers -> "follow_list_no_followers"
                FollowListKind.Following -> "follow_list_no_following"
            },
        )
}

sealed interface FollowListEvent {
    data object Back : FollowListEvent

    /** Loads the next page; ignored while a page is loading, after a failed page, or when there are no more. */
    data object LoadMore : FollowListEvent

    /** Loads again what failed to load, and only that: the first page, or the page that failed. */
    data object Retry : FollowListEvent

    data class Open(val did: Did) : FollowListEvent

    /** Removes [did] from the athlete's followers: their follow waits for approval again. Only when [FollowListState.canRemove]. */
    data class Remove(val did: Did) : FollowListEvent
}
