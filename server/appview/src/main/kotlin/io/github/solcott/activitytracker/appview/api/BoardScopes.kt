package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.LeaderboardBrackets
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.LeaderboardWeightClass
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.eq

// The scope every rank board (segment leaderboards, Mayors, dive-site Regulars) takes: everyone, or the viewer and whom they follow.

/**
 * Whether [scope] (a [LeaderboardScope] value, null for everyone) is the following scope; `InvalidRequest` when unknown, or without a
 * [viewer].
 */
internal fun followingScope(viewer: Did?, scope: String?): Boolean {
    val chosen = scope ?: LeaderboardScope.EVERYONE
    if (chosen !in LeaderboardScope.all) invalidRequest("Unknown scope $chosen")
    val following = chosen == LeaderboardScope.FOLLOWING
    if (following && viewer == null) invalidRequest("The following scope needs a signed-in viewer")
    return following
}

/** With [following], rows whose [author] is [viewer] or someone they effectively follow ([effectivelyFollowedBy]); every row otherwise. */
internal fun followedOrOwn(author: Column<String>, viewer: Did?, following: Boolean): Op<Boolean> {
    val own = viewer?.value
    return if (following && own != null) ownOrFollowed(author, own) else Op.TRUE
}

/**
 * The bracket filters given (segments/leaderboard-brackets), each over [LeaderboardBrackets]' column; `InvalidRequest` for an unknown
 * value. A board applies them its own way: none given means no filter, and with any, an athlete without brackets is on no board.
 */
internal fun bracketFilters(ageGroup: String?, weightClass: String?, gender: String?): List<Op<Boolean>> =
    listOf(
            Triple(ageGroup, LeaderboardAgeGroup.all, LeaderboardBrackets.ageGroup),
            Triple(weightClass, LeaderboardWeightClass.all, LeaderboardBrackets.weightClass),
            Triple(gender, LeaderboardGender.all, LeaderboardBrackets.gender),
        )
        .mapNotNull { (value, known, column) ->
            value?.let {
                if (it !in known) invalidRequest("Unknown bracket $it")
                column eq it
            }
        }
