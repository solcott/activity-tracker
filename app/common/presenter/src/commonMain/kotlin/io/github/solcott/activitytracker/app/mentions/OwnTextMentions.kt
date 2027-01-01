package io.github.solcott.activitytracker.app.mentions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.TextFieldState

/**
 * Mentions in the texts the athlete writes about their own things (feed/mentions): an activity's description, a post, a bio, a report's
 * note. Injected into the presenters of those forms. A text about nothing saved is asked about with what's typed alone, so nothing of an
 * activity that isn't saved yet is sent.
 */
@Inject
class OwnTextMentions(private val feed: FeedRepository, private val units: UnitsRepository) {
    /** The mentions of [field], which describes the saved [activity], or null for any other text. */
    @Composable
    fun composer(field: TextFieldState, activity: AtUri? = null): MentionComposer =
        rememberMentionComposer(field) { q -> feed.ownMentionSuggestions(activity, q) }

    /** Follows a [composer] its form keeps itself, whose field describes the saved [activity], or null for one not saved yet. */
    @Composable
    @NonRestartableComposable
    @Suppress("ComposableNaming") // Emits nothing: it only follows the field.
    internal fun follow(composer: MentionComposer, activity: AtUri?) =
        FollowMentions(composer) { q -> feed.ownMentionSuggestions(activity, q) }

    /**
     * What [composer]'s field shows, for a text that [audience] may read about a saved [activity] of [sport]. Whom a saved text mentions is
     * looked up once it is for fewer than everyone, since only then is there something to say of them.
     */
    @Composable
    fun state(
        composer: MentionComposer,
        audience: String = Visibility.PUBLIC,
        activity: AtUri? = null,
        sport: String? = null,
    ): MentionPickerState {
        val unitSystem by units.units.collectAsState()
        if (audience != Visibility.PUBLIC) {
            LaunchedEffect(composer, activity) { composer.recognise { feed.alreadyMentioned(activity, it) } }
        }
        return composer.state(MentionSubject(author = null, sport = sport), audience, unitSystem)
    }
}

/** These choices with the line about whoever [mentions] names and they leave out (feed/activity-visibility). */
fun VisibilityFields.saying(mentions: MentionComposer): VisibilityFields =
    copy(unseenMentions = MentionTexts.unseenBelowChoices(mentions.people, mentionsAudience))
