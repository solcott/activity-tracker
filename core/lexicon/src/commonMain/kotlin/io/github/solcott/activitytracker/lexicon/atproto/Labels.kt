package io.github.solcott.activitytracker.lexicon.atproto

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `com.atproto.label.record`: a label published as a record in a space, as a group labels what's in its own spaces (clubs/club-moderation).
 * [uri] is the subject: a record's URI (`at:space/…` inside a space, or `at://…`) or an account's DID.
 */
@Serializable
data class LabelRecord(
    val uri: String,
    /** At most [MAX_VAL] characters: `!takedown`, `!hide`, or a value the labeler declares. */
    @SerialName("val") val value: String,
    val cts: Instant,
    /** The version of [uri] it names; absent for any. */
    val cid: String? = null,
    /** When it stops applying; absent for never. */
    val exp: Instant? = null,
    /**
     * Why a club labeled it (clubs/club-moderation): our own field beside the label's, under our namespace's key, which other readers
     * ignore.
     */
    @SerialName(REASON_KEY) val reason: ClubLabelReason? = null,
    @SerialName("\$type") val type: String = Nsid.LABEL_RECORD,
) {
    companion object {
        const val MAX_VAL = 128

        /** The key [reason] is written under. */
        const val REASON_KEY = "app.activitytracker.club.labelReason"
    }
}

/** Label values every labeler shares (`com.atproto.label.defs#labelValue`, the ones this app acts on). */
object LabelValue {
    /** Served to no one but the subject's author. */
    const val TAKEDOWN = "!takedown"
    /** Collapsed behind a warning that can be opened. */
    const val HIDE = "!hide"
}

/** `com.atproto.label.defs#labelValueDefinition#severity`, an open enum. */
object LabelSeverity {
    const val INFORM = "inform"
    const val ALERT = "alert"
    const val NONE = "none"
}

/** `com.atproto.label.defs#labelValueDefinition#blurs`, an open enum. */
object LabelBlurs {
    const val CONTENT = "content"
    const val MEDIA = "media"
    const val NONE = "none"
}

/** `com.atproto.label.defs#labelValueDefinition`: one value a labeler defines, and how clients should show it. */
@Serializable
data class LabelValueDefinition(
    /** `[a-z-]+`, at most 100 characters. */
    val identifier: String,
    /** A [LabelSeverity] value. */
    val severity: String,
    /** A [LabelBlurs] value. */
    val blurs: String,
    val locales: List<LabelValueDefinitionStrings> = emptyList(),
    /** `ignore`, `warn` (the default) or `hide`. */
    val defaultSetting: String? = null,
    val adultOnly: Boolean? = null,
)

/** `com.atproto.label.defs#labelValueDefinitionStrings`: a definition's name and description in one language. */
@Serializable data class LabelValueDefinitionStrings(val lang: String, val name: String, val description: String)
