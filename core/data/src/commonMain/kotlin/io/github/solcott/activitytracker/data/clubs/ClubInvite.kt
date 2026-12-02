package io.github.solcott.activitytracker.data.clubs

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import kotlin.time.Instant

/**
 * A pending invite in the athlete's `org.atgrp.inbox` (clubs/club-invites): the [club] that wrote it as the AppView serves it, the invite's
 * [uri] (which `requestJoin` cites) and [rkey], what it says and when it lapses.
 */
@Immutable
data class ClubInvite(
    val club: ClubViewBasic,
    val uri: String,
    val rkey: String,
    val message: String?,
    val expiresAt: Instant?,
)
