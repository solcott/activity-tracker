package io.github.solcott.activitytracker.app.mentions

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.isNoWiderThan

/** What the list of suggestions and the line above the field say, as text both UIs show (feed/mentions, dev/shared-display-text). */
@Suppress("TooManyFunctions") // One per piece of the list and the lines beside it, which both UIs ask by name.
object MentionTexts {
    /** Why an activity's athlete is offered, in its [sport]'s words: "Rode this"; for a post's, with no sport, "Wrote this". */
    fun author(sport: String?): AppText = AppText.named(if (sport == null) "mention_author_post" else "mention_author_${wordOf(sport)}")

    /** Why someone on the viewer's own activity with them is offered: "Rode with you". */
    fun partner(sport: String): AppText = AppText.named("mention_partner_${wordOf(sport)}")

    /** Why someone who commented is offered. */
    val commented: AppText = AppText.named("mention_commented")

    /** Why a club thread's author is offered in its comments, and why someone who commented there is. */
    val startedThread: AppText = AppText.named("mention_started_thread")

    val replied: AppText = AppText.named("mention_replied")

    /** What someone is in the club whose text it is: "Owner", "Admin", "Moderator" or "Member"; null for a [role] of a newer AppView. */
    fun clubRole(role: String): AppText? =
        when (role) {
            ClubRole.OWNER,
            ClubRole.ADMIN,
            ClubRole.MODERATOR -> AppText.named("club_role_$role")
            CLUB_MEMBER -> AppText.named("club_member")
            else -> null
        }

    /** Why someone outside [club] can't be mentioned in its thread: "Not in Lone Peak Riders". */
    fun notInClub(club: String): AppText = AppText.named("mention_not_in_club", AppText.written(club))

    /** Under the description of a club anyone can open, while it mentions someone (feed/mentions). */
    val anyoneReadsNames: AppText = AppText.named("mention_club_names_public")

    /** Why a place the activity covered is offered: "On this ride". */
    fun onActivity(sport: String): AppText = AppText.named("mention_on_${wordOf(sport)}")

    /** How far a place is from the activity: "1.2 mi from this ride". */
    fun away(meters: Long, sport: String, units: UnitSystem): AppText =
        AppText.named("mention_from_${wordOf(sport)}", StatText.distance(meters.toDouble(), units, AWAY_DECIMALS))

    /** What a segment on no trail is, before its sport. */
    val segment: AppText = AppText.named("mention_segment")

    /** Why [account] can't be mentioned, by the policy that refuses the viewer: "Only mutuals can mention Dan". */
    fun refusal(account: ProfileViewBasic, policy: String): AppText =
        AppText.named(
            if (policy == MentionPolicy.FOLLOWERS) "mention_refused_followers" else "mention_refused_mutuals",
            LabelText.shownName(account),
        )

    /** How many suggestions there are, announced when the list opens. */
    fun count(rows: Int): AppText = AppText.count("mention_suggestions", rows)

    /**
     * Who of those mentioned ([people]) won't see a text for [audience] of [author]'s followers or mutuals, and who will: "Dana won't see
     * this. Only Carol's followers can."; null when they all may, or when it can't be told of anyone. It is said "your followers" when the
     * author is the viewer, for null.
     */
    fun unseen(people: List<MentionedPerson>, author: ProfileViewBasic?, audience: String): AppText? {
        val out = people.outside(audience)
        if (out.isEmpty()) return null
        val who =
            out.singleOrNull()?.let { AppText.named("mention_unseen_one", it.name) } ?: AppText.count("mention_unseen_people", out.size)
        val token =
            when (audience) {
                Visibility.FOLLOWERS -> "followers"
                Visibility.MUTUALS -> "mutuals"
                else -> null
            }
        val readers =
            when {
                token == null ->
                    if (author == null) AppText.named("mention_seen_own") else AppText.named("mention_seen", LabelText.shownName(author))
                author == null -> AppText.named("mention_seen_own_$token")
                else -> AppText.named("mention_seen_$token", LabelText.shownName(author))
            }
        return AppText.sentences(listOf(who, readers))
    }

    /**
     * The same from under the choices of who sees the viewer's own activity: "You mention Dana, who won't see it."; null when everyone
     * mentioned may see what's for [audience], or when it can't be told of anyone.
     */
    fun unseenBelowChoices(people: List<MentionedPerson>, audience: String): AppText? {
        val out = people.outside(audience)
        return when (out.size) {
            0 -> null
            1 -> AppText.named("mention_choice_unseen_one", out.single().name)
            else -> AppText.count("mention_choice_unseen_people", out.size)
        }
    }

    /** Those of them known not to be in [audience]; nobody for Public, which everyone reads. */
    private fun List<MentionedPerson>.outside(audience: String): List<MentionedPerson> =
        if (audience == Visibility.PUBLIC) emptyList() else filter { it.within != null && !Visibility.isNoWiderThan(it.within, audience) }

    /** The word an activity of [sport] goes by in these lines; the sports with none of their own say "activity". */
    private fun wordOf(sport: String): String =
        when (sport) {
            Sport.RIDE,
            Sport.HANDCYCLE -> "ride"
            Sport.RUN -> "run"
            Sport.SWIM -> "swim"
            Sport.WALK -> "walk"
            Sport.HIKE,
            Sport.SNOWSHOE,
            Sport.RUCKING -> "hike"
            Sport.CLIMB,
            Sport.MOUNTAINEERING -> "climb"
            Sport.SKI,
            Sport.XC_SKI -> "ski"
            Sport.ROW -> "row"
            Sport.KAYAK,
            Sport.CANOE,
            Sport.SUP,
            Sport.WHITEWATER -> "paddle"
            Sport.DIVE -> "dive"
            else -> "activity"
        }

    private const val AWAY_DECIMALS = 1

    /** The role of a member who has no other, in `getMentionSuggestions`. */
    private const val CLUB_MEMBER = "member"
}

/**
 * Someone mentioned in a text still being written: their [name], and the narrowest audience of the subject's author they are [within]; null
 * when that can't be told, which nothing says.
 */
data class MentionedPerson(val name: AppText, val within: String?)
