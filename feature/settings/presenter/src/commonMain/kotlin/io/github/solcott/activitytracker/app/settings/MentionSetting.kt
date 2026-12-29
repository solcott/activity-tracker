package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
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
    private val organizations: OrganizationRepository,
    private val setting: OwnProfileSetting<MentionChoice>,
) {
    /** The setting as Settings and its search draw it; null while unknown (not read yet, or unreadable). */
    val choice: SettingsMatch.Choice?
        get() {
            val (policy, approvesFollowers) = setting.current ?: return null
            val saving = setting.saving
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

    /** Saves [policy], unless it's the one that holds, by choice or by default. */
    /** Reads the choice again; false when it can't be read now. */
    internal suspend fun read(): Boolean = setting.read { mentionChoice(profiles, organizations) }

    fun set(policy: String) {
        val before = setting.current ?: return
        if (policy in MentionPolicy.all) setting.save(before.copy(policy = policy)) { profiles.saveMentionPolicy(policy) }
    }
}

@Composable
internal fun rememberMentionSetting(
    profiles: ProfileRepository,
    organizations: OrganizationRepository,
    flights: SingleFlight,
    onError: (UiError?) -> Unit,
): MentionSetting {
    val setting = remember(flights) { OwnProfileSetting<MentionChoice>("mentionPolicy", flights, onError) }
    return remember(profiles, organizations, setting) { MentionSetting(profiles, organizations, setting) }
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
