package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import com.slack.circuit.subcircuit.SubCircuitOuterEvent
import com.slack.circuit.subcircuit.SubCircuitUiState
import com.slack.circuit.subcircuit.SubScreen
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.lexicon.app.BskyPostRecord
import io.github.solcott.activitytracker.textfield.TextFieldState

/**
 * The Bluesky composer (feed/bluesky-cross-post, design D2): a sheet over the athlete's own Public activity [activity] (an AT-URI string)
 * titled [title] (blank when it has none, and its link preview's title stands in), whose text starts as the title, the card under it
 * carrying the activity's link. A sub-screen, so no link opens it.
 */
@Immutable data class BlueskyComposeScreen(val activity: String, val title: String) : SubScreen<BlueskyComposeOuterEvent>

@Immutable
sealed interface BlueskyComposeOuterEvent : SubCircuitOuterEvent {
    /** The sheet is done without posting. */
    data object Closed : BlueskyComposeOuterEvent

    /** The post was queued as [post] (its AT-URI); the sheet is done and the page shows it as on its way. */
    data class Posted(val post: String) : BlueskyComposeOuterEvent
}

/**
 * The owner's Bluesky row in Share's menu (feed/bluesky-cross-post, ui/share-link), shown only for their own Public activity: Post to
 * Bluesky, the post on its way, or the post written, which opens it.
 */
@Immutable
sealed interface BlueskyPostRow {
    data object Offer : BlueskyPostRow

    data object Pending : BlueskyPostRow

    /** The post at [url], its page on Bluesky's web app. */
    data class Posted(val url: String) : BlueskyPostRow
}

/** The link card as Bluesky draws it: [imageUrl] (null without one), [title], [description] and the link's [host]. */
@Immutable
data class BlueskyCardPreview(val title: String, val description: String, val host: String, val imageUrl: String? = null) {
    /** [description] for Swift, whose export leaves out a member of that name (every Swift object has one). */
    val summary: String
        get() = description
}

@Immutable
data class BlueskyComposeState(
    /** The post's text, seeded with the title; the card carries the link. */
    val text: TextFieldState,
    /**
     * The text's length in graphemes, as the presenter read it when it made this state, so typing publishes a new state (a native sheet's
     * count and Post follow it).
     */
    val graphemes: Int,
    /** The card the post will carry; null while it loads. */
    val card: BlueskyCardPreview?,
    /** The post is being queued. */
    val posting: Boolean = false,
    /** Why the last Post failed; the text stays for a retry. */
    val error: UiError? = null,
    /** The session can't post until the athlete signs in again (design D6): the sheet shows the notice in place of Post. */
    val needsSignIn: Boolean = false,
    val eventSink: (BlueskyComposeEvent) -> Unit = {},
) : SubCircuitUiState {
    /** Past Bluesky's 300 graphemes: the count shows it over, and Post waits. */
    val overLimit: Boolean
        get() = graphemes > BskyPostRecord.MAX_TEXT_GRAPHEMES

    /** Graphemes left before the limit; negative when over. */
    val remaining: Int
        get() = BskyPostRecord.MAX_TEXT_GRAPHEMES - graphemes

    /** Post is offered: text that fits, a card, nothing in flight and a session that may post. */
    val canPost: Boolean
        get() = graphemes > 0 && !overLimit && card != null && !posting && !needsSignIn

    /** The sign-in-again notice the sheet shows in place of Post, or null. */
    val signInNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(null, needsSignIn, UiError.Kind.BlueskySignInAgain)
}

sealed interface BlueskyComposeEvent {
    data object Post : BlueskyComposeEvent

    data object Cancel : BlueskyComposeEvent

    data object SignInAgain : BlueskyComposeEvent
}
