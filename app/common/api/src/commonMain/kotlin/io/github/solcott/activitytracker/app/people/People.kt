package io.github.solcott.activitytracker.app.people

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.text.searchKey
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.LatestActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

// The people rules every list of accounts shares (graph/people-lists): who someone is to the viewer, how a list is sectioned by that, what
// a person row says, and its follow action. Chosen here once, for the shared and the native UI (dev/shared-display-text).

/** Who a listed account is to the viewer, from its `viewer` state. */
enum class Relationship {
    /** They and the viewer follow each other effectively. */
    Mutual,

    /** Only they follow the viewer. */
    FollowsYou,

    /** Only the viewer follows them (effectively: a request still waiting is no relationship yet). */
    YouFollow,

    /** Neither, or the viewer's own row. */
    None;

    companion object {
        /** [account]'s relationship to [viewer]; [Relationship.None] for the viewer's own row and when the AppView served no `viewer`. */
        fun of(account: ProfileViewBasic, viewer: Did): Relationship = if (account.did == viewer) None else of(account.viewer)

        /** The relationship [state] says, for an account known not to be the viewer's own (Join activity's inviter). */
        fun of(state: ProfileViewerState?): Relationship {
            val following = state?.following != null && state.followRequested != true
            val followedBy = state?.followedBy != null
            return when {
                following && followedBy -> Mutual
                followedBy -> FollowsYou
                following -> YouFollow
                else -> None
            }
        }
    }
}

/** A section of a list of people, by relationship (DESIGN.md, Relationship sections). */
enum class PeopleSection {
    Mutual,
    FollowsYou,
    /** In follow lists, accounts only the viewer follows; in search results, every account the viewer follows (mutuals too). */
    YouFollow,
    Others,
}

/** One section of a list of people and the accounts loaded into it so far, in the list's order. */
@Immutable
data class PeopleGroup(val section: PeopleSection, val accounts: ImmutableList<ProfileViewBasic>) {
    /** The section's heading with its count: "Mutual (2)". */
    val title: AppText
        get() = PeopleTexts.section(section, accounts.size)
}

/** How lists of people are sectioned by relationship (graph/people-lists). Empty sections are left out. */
object PeopleSections {
    /**
     * Followers or Following, anyone's: Mutual, Follows you, You follow, then Others (no relation to the viewer, and the viewer's own row).
     * On the viewer's own Followers only the first two can fill, and on their own Following only Mutual and You follow.
     */
    fun followList(accounts: List<ProfileViewBasic>, viewer: Did): ImmutableList<PeopleGroup> =
        grouped(accounts) { account ->
            when (Relationship.of(account, viewer)) {
                Relationship.Mutual -> PeopleSection.Mutual
                Relationship.FollowsYou -> PeopleSection.FollowsYou
                Relationship.YouFollow -> PeopleSection.YouFollow
                Relationship.None -> PeopleSection.Others
            }
        }

    /** Search results: accounts the viewer follows (Mutual and You follow) under You follow, then everyone else under Others. */
    fun search(accounts: List<ProfileViewBasic>, viewer: Did): ImmutableList<PeopleGroup> =
        grouped(accounts) { account ->
            when (Relationship.of(account, viewer)) {
                Relationship.Mutual,
                Relationship.YouFollow -> PeopleSection.YouFollow
                Relationship.FollowsYou,
                Relationship.None -> PeopleSection.Others
            }
        }

    private fun grouped(accounts: List<ProfileViewBasic>, sectionOf: (ProfileViewBasic) -> PeopleSection): ImmutableList<PeopleGroup> {
        val bySection = accounts.groupBy(sectionOf)
        return PeopleSection.entries
            .mapNotNull { section -> bySection[section]?.let { PeopleGroup(section, it.toImmutableList()) } }
            .toImmutableList()
    }
}

/** A row's follow action (DESIGN.md, Person row): Follow, Following, or Requested while the follow waits for approval. */
enum class RowFollow {
    Follow,
    Following,
    Requested;

    companion object {
        fun of(state: ProfileViewerState?): RowFollow =
            when {
                state?.following == null -> Follow
                state.followRequested == true -> Requested
                else -> Following
            }
    }
}

/**
 * The follow actions of a list's rows (graph/people-lists, Following from a row): the viewer's follows written from this list laid over
 * what the list loaded, and the rows whose write is running. The row itself (its section, its badge) keeps what was loaded until the list
 * loads again, so nothing moves while the athlete looks. Held by the shared row-follow producer, which fills [eventSink].
 */
@Immutable
data class RowFollows(
    /** The signed-in athlete, whose own row offers no follow. */
    val viewer: Did = Did("did:plc:unknown"),
    /** The viewer state each follow written here left, by account. */
    val written: ImmutableMap<Did, ProfileViewerState> = persistentMapOf(),
    /** Accounts whose follow, unfollow or cancel is being written. */
    val pending: ImmutableSet<Did> = persistentSetOf(),
    val eventSink: (RowFollowEvent) -> Unit = {},
) {
    /** [account]'s follow action, or null on the viewer's own row. */
    fun follow(account: ProfileViewBasic): RowFollow? =
        if (account.did == viewer) null else RowFollow.of(if (account.did in written) written[account.did] else account.viewer)

    /** Whether [account]'s follow is being written, while which its button shows progress and can't be tapped. */
    fun isPending(account: ProfileViewBasic): Boolean = account.did in pending

    /** The event a tap on [account]'s action sends: follow, unfollow, or cancel the request. */
    fun toggle(account: ProfileViewBasic): RowFollowEvent = RowFollowEvent.Toggle(account)
}

sealed interface RowFollowEvent {
    /** Follows [account], or unfollows them, or cancels the request, as the profile's button does. */
    data class Toggle(val account: ProfileViewBasic) : RowFollowEvent
}

/** Finding people in a list as a query is typed (feed/activity-invites' follower search). */
object PeopleSearch {
    /**
     * Whether [profile] is found by [query], as a list of people narrows while it's typed: every word typed starts a word of their name or
     * handle, ignoring case and accents. A blank query finds everyone.
     */
    fun matches(profile: ProfileViewBasic, query: String): Boolean {
        val typed = wordsOf(query)
        if (typed.isEmpty()) return true
        val shown = wordsOf(listOfNotNull(profile.displayName, profile.handle.value).joinToString(" "))
        return typed.all { word -> shown.any { it.startsWith(word) } }
    }

    private fun wordsOf(text: String): List<String> {
        val words = mutableListOf<String>()
        val word = StringBuilder()
        for (c in searchKey(text)) {
            if (c.isLetterOrDigit()) {
                word.append(c)
            } else if (word.isNotEmpty()) {
                words += word.toString()
                word.clear()
            }
        }
        if (word.isNotEmpty()) words += word.toString()
        return words
    }
}

/** What a person row and a list of people say (graph/people-lists), for the shared and the native UI. */
object PeopleTexts {
    /** The relationship badge, or null for none. */
    fun badge(relationship: Relationship): AppText? =
        when (relationship) {
            Relationship.Mutual -> AppText.named("people_relationship_mutual")
            Relationship.FollowsYou -> AppText.named("people_relationship_follows_you")
            Relationship.YouFollow -> AppText.named("people_relationship_you_follow")
            Relationship.None -> null
        }

    /** [account]'s badge for [viewer] in a list that isn't sectioned by relationship. */
    fun badge(account: ProfileViewBasic, viewer: Did): AppText? = badge(Relationship.of(account, viewer))

    /**
     * [account]'s badge in search results, whose sections already say You follow: Mutual, or Follows you among Others, and nothing that
     * repeats the heading.
     */
    fun searchBadge(account: ProfileViewBasic, viewer: Did): AppText? =
        Relationship.of(account, viewer).takeIf { it != Relationship.YouFollow }?.let(::badge)

    /** A section's heading with how many of its accounts are loaded: "Mutual (2)". */
    fun section(section: PeopleSection, count: Int): AppText =
        AppText.named(
            "people_section_count",
            AppText.named(
                when (section) {
                    PeopleSection.Mutual -> "people_section_mutual"
                    PeopleSection.FollowsYou -> "people_section_follows_you"
                    PeopleSection.YouFollow -> "people_section_you_follow"
                    PeopleSection.Others -> "people_section_others"
                },
            ),
            AppText.whole(count),
        )

    /** The row's follow button. */
    fun follow(follow: RowFollow): AppText =
        AppText.named(
            when (follow) {
                RowFollow.Follow -> "profile_follow"
                RowFollow.Following -> "profile_following"
                RowFollow.Requested -> "profile_requested"
            },
        )

    /**
     * The latest activity line: "Ride · 2 days ago · 42 km", in [units]. Without how long ago when no start is served, and without the
     * distance when it has none; null with no activity.
     */
    fun latestActivity(latest: LatestActivity?, now: Instant, units: UnitSystem): AppText? {
        latest ?: return null
        val parts =
            listOfNotNull(
                LabelText.sport(latest.sport),
                latest.startedAt?.let { ago(now - it) },
                latest.distance?.let { distance(it, units) },
            )
        return parts.reduce { line, next -> AppText.named("people_dot_pair", line, next) }
    }

    /** [account]'s latest activity line, as [latestActivity]. */
    fun latestActivity(account: ProfileViewBasic, now: Instant, units: UnitSystem): AppText? =
        latestActivity(account.latestActivity, now, units)

    /**
     * A row's distance, brief: whole kilometers or miles from 10 up, one decimal below ("42 km", "2.4 km"), its unit kept on the number's
     * line (graph/people-lists).
     */
    fun distance(meters: Long, units: UnitSystem): AppText {
        val value = UnitConversions.toDistanceUnit(meters.toDouble(), units)
        val decimals = if (value < WHOLE_DISTANCE_FROM) 1 else 0
        val text = AppText.written(formatDecimal(value, decimals, trimZeros = true))
        return when (units) {
            UnitSystem.Metric -> AppText.named("people_distance_km", text)
            UnitSystem.Imperial -> AppText.named("people_distance_mi", text)
        }
    }

    /** How long ago: "2 days ago", never less than a minute (a start a little ahead of the device's clock reads as just now). */
    fun ago(elapsed: Duration): AppText = AppText.named("people_ago", DurationText.approximate(elapsed.coerceAtLeast(Duration.ZERO)))

    /** [account]'s listed sports, at most [max], as tokens for the sport icons. */
    fun sports(account: ProfileViewBasic, max: Int = MAX_SPORT_ICONS): ImmutableList<String> =
        account.sports.orEmpty().take(max).toImmutableList()

    /** How many sport icons a row shows at most. */
    const val MAX_SPORT_ICONS: Int = 4

    /** From how many kilometers or miles a row's distance drops its decimal. */
    private const val WHOLE_DISTANCE_FROM = 10.0
}
