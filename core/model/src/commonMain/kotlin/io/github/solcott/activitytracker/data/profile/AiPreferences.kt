package io.github.solcott.activitytracker.data.profile

import androidx.compose.runtime.Immutable

/** The four uses a `community.lexicon.preference.ai` record declares (profile/ai-preference). */
enum class AiUse {
    TRAINING,
    INFERENCE,
    SYNTHETIC_CONTENT,
    EMBEDDING,
}

/** Each [AiUse]'s answer: true allowed, false not allowed, null none declared. */
@Immutable
data class AiUses(
    val training: Boolean? = null,
    val inference: Boolean? = null,
    val syntheticContent: Boolean? = null,
    val embedding: Boolean? = null,
) {
    operator fun get(use: AiUse): Boolean? =
        when (use) {
            AiUse.TRAINING -> training
            AiUse.INFERENCE -> inference
            AiUse.SYNTHETIC_CONTENT -> syntheticContent
            AiUse.EMBEDDING -> embedding
        }

    /** These uses with [use] set to [allow]. */
    fun with(use: AiUse, allow: Boolean?): AiUses =
        when (use) {
            AiUse.TRAINING -> copy(training = allow)
            AiUse.INFERENCE -> copy(inference = allow)
            AiUse.SYNTHETIC_CONTENT -> copy(syntheticContent = allow)
            AiUse.EMBEDDING -> copy(embedding = allow)
        }

    /** Whether every use is answered [allow]. */
    fun all(allow: Boolean): Boolean = AiUse.entries.all { get(it) == allow }

    /** Whether no use is answered. */
    val isEmpty: Boolean
        get() = AiUse.entries.all { get(it) == null }

    companion object {
        /** Every use answered [allow]. */
        fun every(allow: Boolean): AiUses = AiUses(allow, allow, allow, allow)
    }
}

/**
 * What the athlete's repo says of AI use (profile/ai-preference), as the AI use page shows it. [ours] is the uses the app's own collections
 * declare, when they all declare the same, or null when none has a record; [varies] says they differ (another app wrote some of them).
 * [accountWide] is the account-wide `self` record's uses, which only another app writes; null when there is none.
 */
@Immutable
data class AiPreferences(val ours: AiUses? = null, val varies: Boolean = false, val accountWide: AiUses? = null) {
    /** What the settings row says. */
    val summary: AiSummary
        get() =
            when {
                varies -> AiSummary.MIXED
                ours == null || ours.isEmpty -> AiSummary.NO_PREFERENCE
                ours.all(true) -> AiSummary.ALLOWED
                ours.all(false) -> AiSummary.NOT_ALLOWED
                else -> AiSummary.MIXED
            }
}

/** The AI use row's summary. */
enum class AiSummary {
    ALLOWED,
    NOT_ALLOWED,
    MIXED,
    NO_PREFERENCE,
}
