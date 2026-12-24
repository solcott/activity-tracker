package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.profile.OrganizationRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import kotlinx.collections.immutable.toImmutableList

/** What the setting reads: the [policy] that holds now, and whether the athlete approves followers, which Followers' line says. */
@Immutable internal data class MentionChoice(val policy: String, val approvesFollowers: Boolean)

/**
 * Settings' "Who can mention you" (graph/mention-policy): read from the athlete's own profile record (with what is queued laid over it) on
 * opening, and saved through the outbox as soon as it's chosen. It shows the saved choice, so a failed save leaves it as it was.
 */
@Stable
class MentionSetting
internal constructor(
    private val profiles: ProfileRepository,
    private val current: MutableState<MentionChoice?>,
    private val flights: SingleFlight,
    private val onError: (UiError?) -> Unit,
) {
    /** The setting as Settings and its search draw it; null while unknown (not read yet, or unreadable). */
    val choice: SettingsMatch.Choice?
        get() {
            val (policy, approvesFollowers) = current.value ?: return null
            val saving = flights.isRunning(KEY)
            return SettingsMatch.Choice(
                SettingsIndex.Keys.MENTIONS,
                AppText.named("settings_mentions"),
                summary = SettingsTexts.mentionPolicy(policy),
                options = SettingsTexts.mentionOptions(approvesFollowers).toImmutableList(),
                selected = policy,
                enabled = !saving,
                note = AppText.named("settings_saving").takeIf { saving },
                explanation = SettingsTexts.mentionsExplanation,
            )
        }

    /** Saves [policy], also when it's what holds by default: the athlete has then chosen it. */
    fun set(policy: String) {
        val before = current.value ?: return
        if (policy == before.policy || policy !in MentionPolicy.all) return
        onError(null)
        flights.launchAction(KEY, UiError.Kind.SaveSettings, onError) {
            profiles.saveMentionPolicy(policy)
            current.value = before.copy(policy = policy)
        }
    }

    private companion object {
        const val KEY = "mentionPolicy"
    }
}

@Composable
internal fun rememberMentionSetting(
    profiles: ProfileRepository,
    organizations: OrganizationRepository,
    flights: SingleFlight,
    onError: (UiError?) -> Unit,
): MentionSetting {
    val current = remember { mutableStateOf<MentionChoice?>(null) }
    LaunchedEffect(Unit) { current.value = runSuspendCatching { mentionChoice(profiles, organizations) }.getOrNull() }
    return remember(profiles, flights) { MentionSetting(profiles, current, flights, onError) }
}

/** The choice that holds: the record's, an unknown one read as Mutuals; without one Mutuals, or Public for an organization. */
private suspend fun mentionChoice(profiles: ProfileRepository, organizations: OrganizationRepository): MentionChoice {
    val record = profiles.ownProfileRecord()
    val chosen = record?.mentionPolicy
    val policy =
        when {
            chosen != null -> chosen.takeIf { it in MentionPolicy.all } ?: MentionPolicy.MUTUALS
            organizations.own() != null -> MentionPolicy.PUBLIC
            else -> MentionPolicy.MUTUALS
        }
    return MentionChoice(policy, approvesFollowers = record?.followPolicy == FollowPolicy.APPROVE)
}
