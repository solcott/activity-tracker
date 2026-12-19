package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.hashedRkey
import io.github.solcott.activitytracker.lexicon.AtUri

/**
 * The rkey of the athlete's `feed.commentHide` of [comment] ([hashedRkey]): one per comment, so hiding is an idempotent put and unhiding a
 * delete with no lookup. The AppView ignores a hide stored under any other rkey.
 */
suspend fun commentHideRkey(comment: AtUri): String = hashedRkey(comment)

/** The rkey of the athlete's `feed.segmentStar` of [segment] ([hashedRkey]): one star per segment, put the same on any device. */
suspend fun segmentStarRkey(segment: AtUri): String = hashedRkey(segment)

/**
 * The rkey of the athlete's `feed.trailDetailVote` on [suggestion] ([hashedRkey]): one vote per suggestion, whatever its version, so
 * changing it is a put of the same record even when the AppView no longer reports the old one.
 */
suspend fun trailVoteRkey(suggestion: AtUri): String = hashedRkey(suggestion)

/**
 * The rkey of the athlete's `feed.trailDetailVote` confirming [segment]'s [detail] ([hashedRkey]): one confirmation per detail, whatever
 * value it names.
 */
suspend fun trailConfirmationRkey(segment: AtUri, detail: String): String = hashedRkey("${segment.value}#$detail")
