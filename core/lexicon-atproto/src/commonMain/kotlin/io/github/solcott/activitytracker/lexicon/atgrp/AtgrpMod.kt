package io.github.solcott.activitytracker.lexicon.atgrp

import io.github.solcott.activitytracker.lexicon.Did
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/*
 * Atmosphere Groups' moderation (`org.atgrp.mod.*` and `org.atgrp.labeler`), generated from the lexicons the group host serves (its
 * `group-host` entry in `lexicons/upstream.json`), copied into `lexicons/org/atgrp/` (dev/lexicon-mirror). Each group is its own moderation service:
 * reports and appeals reach its host, moderators answer them there, and its decisions are `com.atproto.label.record`s it writes in its own
 * spaces (clubs/club-moderation). The host keeps report state; the AppView stores none of it. What's here is group-host's own views, which
 * have no lexicons, and the order a report sheet offers the reasons in.
 */

/** Every [ModReasonType], in the order a report sheet offers them. */
val ModReasonType.ALL: List<String>
    get() = MOD_REASON_TYPES

private val MOD_REASON_TYPES =
    listOf(
        ModReasonType.RUDE,
        ModReasonType.SPAM,
        ModReasonType.VIOLATION,
        ModReasonType.MISLEADING,
        ModReasonType.NSFW,
        ModReasonType.OTHER,
    )

/** `org.atgrp.internal.defs#actorView` (group-host's own): a person as a view names them. */
@Serializable data class AtgrpActorView(val did: Did, val handle: String? = null)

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
