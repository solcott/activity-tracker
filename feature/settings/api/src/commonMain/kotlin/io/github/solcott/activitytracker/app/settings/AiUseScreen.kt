package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AiPreferences
import io.github.solcott.activitytracker.data.profile.AiSummary
import io.github.solcott.activitytracker.data.profile.AiUse
import io.github.solcott.activitytracker.data.profile.AiUses
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Whether AI may use what the athlete shares publicly in the app (profile/ai-preference): a page of Settings with three choices setting all
 * four uses at once, an Advanced strip setting each, and a notice when another app set a preference for the whole account. Each change is
 * saved at once as public `community.lexicon.preference.ai` records, one per collection the app writes.
 */
@CircuitSerializable(SessionScope::class) data object AiUseScreen : SettingsPage

@Immutable
data class AiUseState(
    /** What the athlete's repo says, with a save running shown over it. */
    val preferences: ContentState<AiPreferences> = ContentState(AiPreferences()),
    /** Whether a save is running: one at a time, so a failure can show the value before it. */
    val saving: Boolean = false,
    /** Why the last save failed; the page shows what was stored before it. */
    val error: UiError? = null,
    val eventSink: (AiUseEvent) -> Unit = {},
) : CircuitUiState {
    /** The preferences shown, typed: Swift reads them here, since [preferences]' value is erased (dev/ios-swift-interop). */
    val shown: AiPreferences
        get() = preferences.data

    /** Whether the page has read the athlete's records yet; the choices are offered only once it has. */
    val loaded: Boolean
        get() = preferences.hasLoaded

    /** Whether a choice can be made now: the records read and no save running. */
    val canChange: Boolean
        get() = loaded && !saving

    /** The three choices, in order. */
    val choices: ImmutableList<ChoiceOption>
        get() = AiUseTexts.choices

    /** The choice marked: Allow, Don't allow or No preference by its key, or null when the uses are mixed. */
    val chosenKey: String?
        get() =
            when (shown.summary) {
                AiSummary.ALLOWED -> AiUseTexts.ALLOW
                AiSummary.NOT_ALLOWED -> AiUseTexts.DENY
                AiSummary.NO_PREFERENCE -> AiUseTexts.NONE
                AiSummary.MIXED -> null
            }

    /** The four uses the Advanced strip sets, in order. */
    val uses: ImmutableList<AiUseOption>
        get() = USE_OPTIONS

    /** [option]'s segment key: [AiUseTexts.ALLOW], [AiUseTexts.DENY], or [AiUseTexts.NONE] while its use isn't said. */
    fun segmentKey(option: AiUseOption): String =
        when (allowed(option)) {
            true -> AiUseTexts.ALLOW
            false -> AiUseTexts.DENY
            null -> AiUseTexts.NONE
        }

    /** Whether [option]'s use is allowed (true), not allowed (false) or not said (null). */
    fun allowed(option: AiUseOption): Boolean? = shown.ours?.get(option.use)

    /** Whether another app set a preference for the whole account, which the page shows in a notice. */
    val offersNotice: Boolean
        get() = shown.accountWide?.isEmpty == false
}

/**
 * One AI use the Advanced strip sets, with its label and what it means. A list of an enum's values can't reach Swift, so each holds its
 * value as a property (dev/ios-swift-interop).
 */
@Immutable data class AiUseOption(val use: AiUse, val title: AppText, val line: AppText)

private val USE_OPTIONS: ImmutableList<AiUseOption> =
    persistentListOf(
        AiUseOption(AiUse.TRAINING, AppText.named("ai_use_training"), AppText.named("ai_use_training_line")),
        AiUseOption(AiUse.INFERENCE, AppText.named("ai_use_inference"), AppText.named("ai_use_inference_line")),
        AiUseOption(AiUse.SYNTHETIC_CONTENT, AppText.named("ai_use_synthetic"), AppText.named("ai_use_synthetic_line")),
        AiUseOption(AiUse.EMBEDDING, AppText.named("ai_use_embedding"), AppText.named("ai_use_embedding_line")),
    )

sealed interface AiUseEvent {
    data object Back : AiUseEvent

    /** Chooses Allow, Don't allow or No preference ([key], one of [AiUseTexts]' keys) for all four uses. */
    data class Chosen(val key: String) : AiUseEvent

    /** Allows or doesn't allow one use, leaving the others as they are. */
    data class UseChanged(val use: AiUse, val allow: Boolean) : AiUseEvent

    /** Reads the records again after a failed read. */
    data object Retry : AiUseEvent
}

/** What Settings → AI use says (profile/ai-preference). */
object AiUseTexts {
    const val ALLOW: String = "ALLOW"
    const val DENY: String = "DENY"
    const val NONE: String = "NONE"

    val title: AppText = AppText.named("settings_ai_use")

    val intro: ExplanationText
        get() = ExplanationText(AppText.named("ai_use_intro"), AppText.named("ai_use_intro_more"))

    val choices: ImmutableList<ChoiceOption> =
        persistentListOf(
            ChoiceOption(ALLOW, AppText.named("ai_use_allow"), AppText.named("ai_use_allow_line")),
            ChoiceOption(DENY, AppText.named("ai_use_deny"), AppText.named("ai_use_deny_line")),
            ChoiceOption(NONE, AppText.named("ai_use_none"), AppText.named("ai_use_none_line")),
        )

    /** Under the choices while none is marked, since Advanced set the uses apart. */
    val mixedNote: AppText = AppText.named("ai_use_mixed_note")

    val advanced: AppText = AppText.named("ai_use_advanced")

    /** An Advanced row's two segments, keyed [ALLOW] and [DENY]. */
    val segments: ImmutableList<ChoiceOption> =
        persistentListOf(
            ChoiceOption(ALLOW, AppText.named("ai_use_segment_allow")),
            ChoiceOption(DENY, AppText.named("ai_use_segment_deny")),
        )

    val noticeTitle: AppText = AppText.named("ai_use_notice_title")
    val noticeMore: AppText = AppText.named("ai_use_notice_more")

    /** The notice's line: what the account-wide record says of each use it names ("Training not allowed · Inference allowed"). */
    fun noticeLine(state: AiUseState): AppText? {
        val accountWide = state.shown.accountWide ?: return null
        return AppText.dotted(
            state.uses.mapNotNull { option ->
                accountWide[option.use]?.let { AppText.named(if (it) "ai_use_notice_allowed" else "ai_use_notice_denied", option.title) }
            },
        )
    }

    /** What stands under the choices while it applies: saving, or that the uses are mixed; else null. */
    fun status(state: AiUseState): AppText? =
        when {
            state.saving -> AppText.named("settings_saving")
            state.loaded && state.chosenKey == null -> mixedNote
            else -> null
        }

    /** The Settings list's line under AI use, and the Advanced strip's summary; null while unread. */
    fun summary(preferences: AiPreferences?): AppText? = preferences?.let {
        AppText.named(
            when (it.summary) {
                AiSummary.ALLOWED -> "settings_ai_summary_allowed"
                AiSummary.NOT_ALLOWED -> "settings_ai_summary_not_allowed"
                AiSummary.MIXED -> "settings_ai_summary_mixed"
                AiSummary.NO_PREFERENCE -> "settings_ai_summary_none"
            },
        )
    }

    /** The uses a choice ([key]) sets: all allowed, all not allowed, or none said. */
    fun usesFor(key: String): AiUses? =
        when (key) {
            ALLOW -> AiUses.every(true)
            DENY -> AiUses.every(false)
            else -> null
        }
}
