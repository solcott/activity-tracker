package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.subcircuit.SubCircuitInject
import com.slack.circuit.subcircuit.SubPresenter
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.BlueskyPosts
import io.github.solcott.activitytracker.data.activity.LinkCard
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf

/**
 * The Bluesky composer (feed/bluesky-cross-post, design D2): the text, seeded with the title, a blank line and the canonical link (an
 * untitled activity's link alone until its preview names it, unless the athlete has typed by then), counted in graphemes; the activity's
 * link card from its preview (design D3), or its title alone when the preview can't be read; and Post, which queues the post through the
 * outbox and closes. A session without the post scope shows the sign-in-again notice instead and keeps the text through signing in again
 * (design D6).
 */
@SubCircuitInject(BlueskyComposeScreen::class, SessionScope::class)
@Inject
class BlueskyComposePresenter(
    private val screen: BlueskyComposeScreen,
    private val posting: BlueskyPosting,
    private val shareLinks: ShareLinks,
    private val auth: AuthRepository,
) : SubPresenter<BlueskyComposeOuterEvent, BlueskyComposeState> {
    @Composable
    override fun present(outerEventSink: (BlueskyComposeOuterEvent) -> Unit): BlueskyComposeState {
        val link = rememberRetained {
            checkNotNull(shareLinks.of(ActivityDetailScreen(screen.activity))) { "An activity always has a link" }
        }
        val text = rememberRetained { textFieldStateOf(seedOf(screen.title, link)) }
        val card by
            produceRetainedState<LinkCard?>(null, link) {
                val preview = posting.card(link)
                if (screen.title.isBlank() && preview != null && text.text.toString() == link) {
                    text.setTextAndPlaceCursorAtEnd(seedOf(preview.title, link))
                }
                value = preview ?: LinkCard(uri = link, title = screen.title.ifBlank { hostOf(link) }, description = "", image = null)
            }
        val canPost by posting.canPostUpdates.collectAsRetainedState(posting.canPost)
        var error by rememberRetained { mutableStateOf<UiError?>(null) }
        var posted by rememberRetained { mutableStateOf(false) }
        val flights = rememberSingleFlight()
        // Read here, in composition, so typing in a native field publishes a new state (the count and Post follow it there).
        val written = text.text.toString()
        val shown = card
        return BlueskyComposeState(
            text = text,
            graphemes = graphemeCount(written.trim()),
            card = shown?.let { BlueskyCardPreview(it.title, it.description, hostOf(link), it.image?.url?.ifEmpty { null }) },
            posting = flights.isRunning(BlueskyComposeEvent.Post) || posted,
            error = error,
            needsSignIn = !canPost,
        ) { event ->
            when (event) {
                BlueskyComposeEvent.Post -> {
                    val picked = card
                    val body = text.text.toString().trim()
                    val ready = canPost && !posted
                    if (picked != null && ready && BlueskyPosts.fits(body)) {
                        error = null
                        flights.launchAction(BlueskyComposeEvent.Post, UiError.Kind.PostToBluesky, onError = { error = it }) {
                            val post = posting.post(AtUri(screen.activity), body, picked)
                            posted = true
                            outerEventSink(BlueskyComposeOuterEvent.Posted(post.value))
                        }
                    }
                }
                BlueskyComposeEvent.Cancel -> outerEventSink(BlueskyComposeOuterEvent.Closed)
                BlueskyComposeEvent.SignInAgain -> flights.launch(BlueskyComposeEvent.SignInAgain) { auth.signInAgain() }
            }
        }
    }
}

/** The text the composer starts with: [title], a blank line and [link], or [link] alone without a title. */
private fun seedOf(title: String, link: String): String = if (title.isBlank()) link else "$title\n\n$link"

/** The host a card names under its title, as Bluesky draws it. */
private fun hostOf(link: String): String = link.substringAfter("://").substringBefore('/').substringBefore('?')
