package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError

/** The Bluesky composer's states (feed/bluesky-cross-post): every one both sheets draw. */
object BlueskyComposeSamples {
    private const val LINK = "https://activitytracker.app/profile/did:plc:alice/activity/3lbq2xv7k2c2a"
    private const val TEXT = "Sunrise loop\n\n$LINK"

    private val card =
        BlueskyCardPreview(
            title = "Sunrise loop",
            description = "Morning ride · 42.0 km · 1 h 38 min",
            host = "activitytracker.app",
            imageUrl = "https://activitytracker.app/preview/activity/did:plc:alice/3lbq2xv7k2c2a.png",
        )

    private fun state(text: String = TEXT, card: BlueskyCardPreview? = this.card) =
        BlueskyComposeState(text = textFieldStateOf(text), graphemes = graphemeCount(text.trim()), card = card)

    val loaded: BlueskyComposeState
        get() = state()

    val all: Map<String, BlueskyComposeState>
        get() =
            mapOf(
                SampleKind.LOADED to loaded,
                // The preview couldn't be read: the activity's title, no image.
                "noImage" to state(card = card.copy(description = "", imageUrl = null)),
                "cardLoading" to state(card = null),
                "overLimit" to state(text = "Sunrise loop. " + "Long climb, cold descent. ".repeat(12) + LINK),
                "posting" to state().copy(posting = true),
                "failed" to state().copy(error = UiError(UiError.Kind.PostToBluesky, DataError.Network)),
                // A session signed in before the app asked to post (design D6).
                "signInAgain" to state().copy(needsSignIn = true),
            )
}
