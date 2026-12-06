package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.Did

/*
 * The follow graph (`app.activitytracker.graph.*`) is generated from `lexicons/app/activitytracker/graph/` (dev/lexicon-mirror). What's
 * here is what the generated types can't hold: the rkey of each record keyed by its subject, so writing one is an idempotent putRecord
 * and deleting it needs no lookup. The AppView ignores one stored under any other rkey.
 */

/** The rkey of [subject]'s approval: their DID, so there's one per follower. */
fun FollowApprovalRecord.Companion.rkey(subject: Did): String = subject.value

/** The rkey of the decline of [subject]'s follow request: their DID. */
fun FollowDeclineRecord.Companion.rkey(subject: Did): String = subject.value

/** The rkey of the athlete's block of [subject]: its DID. */
fun BlockRecord.Companion.rkey(subject: Did): String = subject.value

/** The rkey of the athlete's mute of [subject]: its DID. */
fun MuteRecord.Companion.rkey(subject: Did): String = subject.value
