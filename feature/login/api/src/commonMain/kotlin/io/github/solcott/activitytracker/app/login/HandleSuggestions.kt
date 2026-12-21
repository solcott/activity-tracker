package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The accounts the handle field suggests (auth/handle-typeahead, design D3): this device's remembered accounts, then the AppView's matches,
 * then Bluesky's while its search is on, each account once. Owned by the login presenter's holder, which fills [eventSink].
 */
@Immutable
data class HandleSuggestions(
    /** Whether the UI draws the suggestions now: the field has focus and there is something to say. */
    val shown: Boolean = false,
    val device: ImmutableList<HandleSuggestion> = persistentListOf(),
    val appView: ImmutableList<HandleSuggestion> = persistentListOf(),
    val bluesky: ImmutableList<HandleSuggestion> = persistentListOf(),
    val offer: BlueskyOffer = BlueskyOffer.None,
    val status: SuggestionStatus = SuggestionStatus.Idle,
    val eventSink: (HandleSuggestionsEvent) -> Unit = {},
) {
    /** Every row in the order shown, for a list the keyboard moves through (desktop and web). */
    val rows: ImmutableList<HandleSuggestion>
        get() = (device + appView + bluesky).toImmutableList()
}

/** One suggested account. Only [Source.Device] rows can be forgotten. */
@Immutable
data class HandleSuggestion(
    val did: String,
    val handle: String,
    val displayName: String?,
    val avatarUrl: String?,
    val source: Source,
) {
    enum class Source {
        Device,
        AppView,
        Bluesky,
    }

    val forgettable: Boolean
        get() = source == Source.Device

    /** The name in semibold, falling back to the handle. */
    val title: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: handle
}

/** The row offering Bluesky's search: none, the offer, the offer opened to explain, or the search on with Turn off. */
enum class BlueskyOffer {
    None,
    Offer,
    Explaining,
    On,
}

/** One line after the rows: nothing, still looking, a source that couldn't answer, or no match anywhere. */
enum class SuggestionStatus {
    Idle,
    Loading,
    Unavailable,
    NoMatches,
}

sealed interface HandleSuggestionsEvent {
    /** The handle field gained or lost focus. */
    data class Focus(val focused: Boolean) : HandleSuggestionsEvent

    /** Fill the field with [handle] and sign in. */
    data class Pick(val handle: String) : HandleSuggestionsEvent

    /** Stop offering [did] on this device. */
    data class Forget(val did: String) : HandleSuggestionsEvent

    /** Open the offer to say what searching Bluesky sends. */
    data object OfferBluesky : HandleSuggestionsEvent

    /** Turn Bluesky's search on for this device. */
    data object SearchBluesky : HandleSuggestionsEvent

    /** Close the explanation, sending nothing. */
    data object NotNow : HandleSuggestionsEvent

    /** Turn Bluesky's search off for this device. */
    data object TurnOffBluesky : HandleSuggestionsEvent
}

/** The suggestions' text (dev/shared-display-text). */
object HandleSuggestionTexts {
    val device: AppText
        get() = AppText.named("login_suggestions_device")

    val appView: AppText
        get() = AppText.named("login_suggestions_app")

    val bluesky: AppText
        get() = AppText.named("login_suggestions_bluesky")

    /** The × button's label: "Forget alice.test on this device". */
    fun forget(row: HandleSuggestion): AppText = AppText.named("login_suggestions_forget", AppText.written(row.handle))

    val offer: AppText
        get() = AppText.named("login_suggestions_offer")

    val offerExplain: AppText
        get() = AppText.named("login_suggestions_offer_explain")

    val searchBluesky: AppText
        get() = AppText.named("login_suggestions_search_bluesky")

    val notNow: AppText
        get() = AppText.named("login_suggestions_not_now")

    val blueskyOn: AppText
        get() = AppText.named("login_suggestions_bluesky_on")

    val turnOff: AppText
        get() = AppText.named("login_suggestions_turn_off")

    /** The line for [status], or null for none. */
    fun status(status: SuggestionStatus): AppText? =
        when (status) {
            SuggestionStatus.Idle -> null
            SuggestionStatus.Loading -> AppText.named("login_suggestions_loading")
            SuggestionStatus.Unavailable -> AppText.named("login_suggestions_unavailable")
            SuggestionStatus.NoMatches -> AppText.named("login_suggestions_none")
        }

    /** "No account found for that handle", shown where a failed sign-in shows (design D6). */
    val handleMissing: AppText
        get() = AppText.named("error_sign_in_find_account")
}
