package io.github.solcott.activitytracker.lexicon.atgrp

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.OpenUnionSerializer
import io.github.solcott.activitytracker.lexicon.atproto.LabelValueDefinition
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject

/*
 * Atmosphere Groups' moderation (`org.atgrp.mod.*` and `org.atgrp.labeler`), copied into `lexicons/org/atgrp/` from the lexicons group-host
 * 0.10.0 serves (the image pinned in docker/compose.yaml). Each group is its own moderation service: reports and appeals reach its host,
 * moderators answer them there, and its decisions are `com.atproto.label.record`s it writes in its own spaces (clubs/club-moderation).
 * The host keeps report state; the AppView stores none of it.
 */

/** `org.atgrp.mod.defs#reasonType`, an open enum. */
object ModReasonType {
    const val SPAM = "org.atgrp.mod.defs#reasonSpam"
    /** Breaks a group rule: cite it in `rule`. */
    const val VIOLATION = "org.atgrp.mod.defs#reasonViolation"
    const val MISLEADING = "org.atgrp.mod.defs#reasonMisleading"
    const val NSFW = "org.atgrp.mod.defs#reasonNsfw"
    const val RUDE = "org.atgrp.mod.defs#reasonRude"
    const val OTHER = "org.atgrp.mod.defs#reasonOther"

    /** Every known value, in the order a report sheet offers them. */
    val ALL = listOf(RUDE, SPAM, VIOLATION, MISLEADING, NSFW, OTHER)
}

/** `org.atgrp.mod.defs#subjectView#status` and `statusEvent#status`. */
object ModStatus {
    const val OPEN = "open"
    const val RESOLVED = "resolved"
}

/** The `sort` values of the mod queries. */
object ModSort {
    const val OLDEST = "oldest"
    const val NEWEST = "newest"
    /** `querySubjects` only: the latest `updatedAt` first. */
    const val UPDATED = "updated"
}

/**
 * `org.atgrp.labeler`, in a group's members space (key `self`): the label values the group applies, their definitions, and the reports it
 * accepts. An absent list accepts everything.
 */
@Serializable
data class LabelerRecord(
    val policies: LabelerPolicies,
    /** [ModReasonType] values accepted; absent for all. */
    val reasonTypes: List<String>? = null,
    /** `account` and `record`; absent for both. */
    val subjectTypes: List<String>? = null,
    /** Record collections accepted; absent for all. */
    val subjectCollections: List<String>? = null,
    @SerialName("\$type") val type: String = Nsid.ATGRP_LABELER,
)

/** `org.atgrp.labeler#policies`. */
@Serializable
data class LabelerPolicies(
    /** The values the group applies, its own and the shared ones (`!takedown`, `!hide`). */
    val labelValues: List<String>,
    /** How its own values are shown; a value without one is shown as a neutral warning. */
    val labelValueDefinitions: List<LabelValueDefinition>? = null,
)

/** `org.atgrp.internal.defs#actorView` (group-host's own): a person as a view names them. */
@Serializable data class AtgrpActorView(val did: Did, val handle: String? = null)

/** `org.atgrp.mod.defs#subjectView`: a subject in the group's moderation queue. */
@Serializable
data class ModSubjectView(
    /** An account DID or a record URI (`at:space/…` for a record in one of the group's spaces). */
    val subject: String,
    /** A [ModStatus] value. */
    val status: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val cid: String? = null,
    val reportCount: Int? = null,
    val tags: List<String>? = null,
    /** Whose the subject is. */
    val actor: AtgrpActorView? = null,
)

/** `org.atgrp.mod.defs#eventView`: one event in a subject's history. */
@Serializable
data class ModEventView(
    val eventId: String,
    val createdAt: Instant,
    val subject: String,
    val event: ModEvent,
    val cid: String? = null,
    /** May be withheld to protect reporters and moderators. */
    val createdBy: Did? = null,
    val creator: AtgrpActorView? = null,
)

/** `org.atgrp.mod.defs#eventView#event`, an open union. */
@Serializable(with = ModEventSerializer::class)
sealed interface ModEvent {
    /** `#reportEvent`: a report was filed. */
    @Serializable
    data class Report(
        /** A [ModReasonType] value. */
        val reasonType: String,
        val reason: String? = null,
        /** The group rule it cites (`at:space/…`). */
        val rule: String? = null,
        @SerialName("\$type") val type: String = TYPE,
    ) : ModEvent {
        companion object {
            const val TYPE = "${Nsid.ATGRP_MOD_DEFS}#reportEvent"
        }
    }

    /** `#appealEvent`: an appeal was filed. */
    @Serializable
    data class Appeal(val note: String? = null, @SerialName("\$type") val type: String = TYPE) : ModEvent {
        companion object {
            const val TYPE = "${Nsid.ATGRP_MOD_DEFS}#appealEvent"
        }
    }

    /** `#statusEvent`: a moderator changed the status, or added a note only moderators see. */
    @Serializable
    data class Status(val status: String, val note: String? = null, @SerialName("\$type") val type: String = TYPE) : ModEvent {
        companion object {
            const val TYPE = "${Nsid.ATGRP_MOD_DEFS}#statusEvent"
        }
    }

    /** `#tagEvent`. */
    @Serializable
    data class Tag(
        val add: List<String>? = null,
        val remove: List<String>? = null,
        @SerialName("\$type") val type: String = TYPE,
    ) : ModEvent {
        companion object {
            const val TYPE = "${Nsid.ATGRP_MOD_DEFS}#tagEvent"
        }
    }

    /** `#labelEvent`: a label record was written, or [deleted]. */
    @Serializable
    data class Label(
        /** The label record. */
        val uri: String,
        @SerialName("val") val value: String,
        val deleted: Boolean? = null,
        @SerialName("\$type") val type: String = TYPE,
    ) : ModEvent {
        companion object {
            const val TYPE = "${Nsid.ATGRP_MOD_DEFS}#labelEvent"
        }
    }

    /** `#ejectEvent`: the subject was ejected from the group (their membership deleted). */
    @Serializable
    data class Eject(@SerialName("\$type") val type: String = TYPE) : ModEvent {
        companion object {
            const val TYPE = "${Nsid.ATGRP_MOD_DEFS}#ejectEvent"
        }
    }

    data class Unknown(val json: JsonObject) : ModEvent
}

internal object ModEventSerializer : OpenUnionSerializer<ModEvent>("ModEvent") {
    override fun memberFor(type: String?) =
        when (type) {
            ModEvent.Report.TYPE -> ModEvent.Report.serializer()
            ModEvent.Appeal.TYPE -> ModEvent.Appeal.serializer()
            ModEvent.Status.TYPE -> ModEvent.Status.serializer()
            ModEvent.Tag.TYPE -> ModEvent.Tag.serializer()
            ModEvent.Label.TYPE -> ModEvent.Label.serializer()
            ModEvent.Eject.TYPE -> ModEvent.Eject.serializer()
            else -> null
        }

    override fun unknown(json: JsonObject) = ModEvent.Unknown(json)

    override fun encode(encoder: JsonEncoder, value: ModEvent) =
        when (value) {
            is ModEvent.Report -> encoder.encodeSerializableValue(ModEvent.Report.serializer(), value)
            is ModEvent.Appeal -> encoder.encodeSerializableValue(ModEvent.Appeal.serializer(), value)
            is ModEvent.Status -> encoder.encodeSerializableValue(ModEvent.Status.serializer(), value)
            is ModEvent.Tag -> encoder.encodeSerializableValue(ModEvent.Tag.serializer(), value)
            is ModEvent.Label -> encoder.encodeSerializableValue(ModEvent.Label.serializer(), value)
            is ModEvent.Eject -> encoder.encodeSerializableValue(ModEvent.Eject.serializer(), value)
            is ModEvent.Unknown -> encoder.encodeJsonElement(value.json)
        }
}

/**
 * `org.atgrp.internal.defs#modRecordView` (group-host's own): the subject record as the host's index holds it, shown to a moderator whom
 * its space lets read it, taken down or not.
 */
@Serializable
data class ModRecordView(
    val uri: String,
    val cid: String,
    val value: JsonElement,
    val createdAt: Instant,
    /** Whether a `!takedown` of the group's keeps this version from everyone reading the space. */
    val takenDown: Boolean,
)

/** The lexicons' `maxGraphemes` for a report's reason and an appeal's note. Subjects are carried as written: a DID, or a record URI. */
private const val MAX_NOTE = 2000

/** `org.atgrp.mod.submitReport`, with the reporter's service auth: opens or reopens [Input.subject] in the group's queue. */
object SubmitReport {
    const val MAX_REASON_GRAPHEMES = MAX_NOTE

    @Serializable
    data class Input(
        val group: Did,
        val subject: String,
        /** A [ModReasonType] value. */
        val reasonType: String,
        val cid: String? = null,
        val reason: String? = null,
        /** The group rule broken (`at:space/…`), for [ModReasonType.VIOLATION]. */
        val rule: String? = null,
    )

    @Serializable data class Output(val eventId: String, val createdAt: Instant)

    val method = XrpcProcedure(Nsid.ATGRP_MOD_SUBMIT_REPORT, Input.serializer(), Output.serializer())
}

/** `org.atgrp.mod.querySubjects`, as the group: its moderation queue. */
object QuerySubjects {
    const val MAX_LIMIT = 100

    @Serializable
    data class Params(
        /** A [ModStatus] value; absent for all. */
        val status: String? = null,
        /** A [ModSort] value: `oldest` by default. */
        val sort: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
        /** The group: a group account's session names its own (and may leave it out); a member's service auth names it here. */
        val group: Did? = null,
        /** Only subjects with any of these tags, at most 25. */
        val tags: List<String>? = null,
    )

    @Serializable data class Output(val subjects: List<ModSubjectView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.ATGRP_MOD_QUERY_SUBJECTS, Params.serializer(), Output.serializer())
}

/** `org.atgrp.mod.querySubjectHistory`, as the group: one subject's events, and the record as the host holds it. */
object QuerySubjectHistory {
    const val MAX_LIMIT = 100

    @Serializable
    data class Params(
        val subject: String,
        val sort: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
        /** The group: a group account's session names its own (and may leave it out); a member's service auth names it here. */
        val group: Did? = null,
        /** Only this version of the record. */
        val cid: String? = null,
    )

    @Serializable
    data class Output(val events: List<ModEventView>, val cursor: String? = null, val record: ModRecordView? = null)

    val method = XrpcQuery(Nsid.ATGRP_MOD_QUERY_SUBJECT_HISTORY, Params.serializer(), Output.serializer())
}

/** `org.atgrp.mod.updateSubject`, as the group: change a subject's status or tags, or add a note. Omitted fields stay. */
object UpdateSubject {
    const val SUBJECT_NOT_FOUND = "SubjectNotFound"

    @Serializable
    data class Input(
        val subject: String,
        /** A [ModStatus] value. */
        val status: String? = null,
        val cid: String? = null,
        val note: String? = null,
        val addTags: List<String>? = null,
        val removeTags: List<String>? = null,
        /** The group: a group account's session names its own (and may leave it out); a member's service auth names it here. */
        val group: Did? = null,
    )

    val method = XrpcProcedure(Nsid.ATGRP_MOD_UPDATE_SUBJECT, Input.serializer(), ModSubjectView.serializer())
}

/** `org.atgrp.mod.submitAppeal`, with the author's service auth (former members too): reopens a label or ejection on their own subject. */
object SubmitAppeal {
    const val MAX_NOTE_GRAPHEMES = MAX_NOTE
    const val NOT_APPEALABLE = "NotAppealable"

    @Serializable data class Input(val group: Did, val subject: String, val note: String? = null)

    @Serializable data class Output(val eventId: String, val createdAt: Instant)

    val method = XrpcProcedure(Nsid.ATGRP_MOD_SUBMIT_APPEAL, Input.serializer(), Output.serializer())
}

/**
 * `org.atgrp.mod.querySelfHistory`, with the caller's service auth (former members too): the moderation history of their own account and
 * records, without reports, notes, tags or who acted.
 */
object QuerySelfHistory {
    const val MAX_LIMIT = 100

    @Serializable
    data class Params(
        val group: Did,
        /** Their DID or one of their record URIs; absent for all. */
        val subject: String? = null,
        val sort: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val events: List<ModEventView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.ATGRP_MOD_QUERY_SELF_HISTORY, Params.serializer(), Output.serializer())
}
