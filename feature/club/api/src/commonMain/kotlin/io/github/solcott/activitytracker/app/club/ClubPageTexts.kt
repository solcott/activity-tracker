package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.CardCount
import io.github.solcott.activitytracker.app.calendar.WeekDay
import io.github.solcott.activitytracker.app.calendar.WeekStrip
import io.github.solcott.activitytracker.app.goals.ClubGoalTexts
import io.github.solcott.activitytracker.app.goals.GoalTexts
import io.github.solcott.activitytracker.app.interactions.CommentsState
import io.github.solcott.activitytracker.app.interactions.CommentsTexts
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DomainText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.cancelled
import io.github.solcott.activitytracker.lexicon.app.hasDistance
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * This week at the club (clubs/club-page "The club's week leads for members", design D3): the next upcoming event that isn't cancelled,
 * this week's events from Monday to Sunday, and this week's totals for the club's default sport. Each part is null or empty when there is
 * nothing to show or its load failed; the week strip marks the club's events only, never the days members were active.
 *
 * @property today the viewer's day, which sets the week.
 * @property eventsKnown whether this week's events were read: false while events are off, the club's events can't be read, or the load
 *   failed, which hides the strip.
 */
@Immutable
data class ClubWeek(
    val today: LocalDate,
    val next: ClubEventView? = null,
    val events: ImmutableList<ClubEventView> = persistentListOf(),
    val eventsKnown: Boolean = false,
    val sport: String? = null,
    val total: ClubStatsTotal? = null,
    /** The club's goals in progress (goals/club-goals), a row each under a rule. */
    val goals: ImmutableList<ClubGoalView> = persistentListOf(),
    /** Whether the card ends with "Set a club goal": to owners and admins while the club has no goal in progress. */
    val offersSetGoal: Boolean = false,
    /** Why the club's goals couldn't be read, said with Retry ([ClubEvent.Retry]) in their place. */
    val goalsError: UiError? = null,
) {
    /** Whether the strip shows: this week's events are known and there is one. */
    val showsStrip: Boolean
        get() = eventsKnown && events.isNotEmpty()

    /** Whether the week line shows: something counted this week. */
    val showsTotals: Boolean
        get() = (total?.count ?: 0) > 0

    /** Whether the card has anything to show; with nothing, it is left out. */
    val hasAnything: Boolean
        get() = next != null || showsStrip || showsTotals || goals.isNotEmpty() || offersSetGoal || goalsError != null

    /** This week's events on [day], in the order they start. */
    fun eventsOn(day: LocalDate): List<ClubEventView> = events.filter { ClubPageTexts.dayOf(it) == day }

    companion object {
        /** [events] that fall in [today]'s week and aren't cancelled, soonest first. */
        fun eventsThisWeek(events: List<ClubEventView>, today: LocalDate): List<ClubEventView> =
            events
                .filter { !it.cancelled && WeekStrip.inWeek(ClubPageTexts.dayOf(it), today) }
                .distinctBy { it.uri }
                .sortedBy { it.startsAt }
    }
}

/** The club page's own text (clubs/club-feed, clubs/club-page), for the shared and the native UI. */
@Suppress("TooManyFunctions") // One per line the page, its This week card and its thread rows say, so both UIs ask the same.
object ClubPageTexts {
    /** A rule's heading, numbered from 1 by its [index]: "1. Be kind". */
    fun ruleHeading(index: Int, title: String): AppText =
        AppText.named("club_rule_heading", AppText.whole(index + 1), AppText.written(title))

    /** A tab's label on the control, Discussions with how many threads are new to the viewer: "Discussions · 2". */
    fun tab(tab: ClubTab, unread: Int): AppText =
        if (tab == ClubTab.Discussions && unread > 0) AppText.named("club_tab_discussions_unread", AppText.whole(unread)) else tab(tab)

    /** A tab's label on the view row. */
    fun tab(tab: ClubTab): AppText =
        AppText.named(
            when (tab) {
                ClubTab.Feed -> "club_tab_feed"
                ClubTab.Events -> "club_tab_events"
                ClubTab.Trails -> "steward_tab"
                ClubTab.Members -> "club_tab_members"
                ClubTab.Discussions -> "club_tab_discussions"
                ClubTab.Stats -> "club_tab_stats"
                ClubTab.About -> "club_tab_about"
            },
        )

    /** The full header's line under the name: the club's sports and place, then its member count (design D2). */
    fun headerLine(state: ClubState): AppText? =
        AppText.dotted(listOfNotNull(state.view?.basic?.let(ClubTexts::summary), state.membersText))

    /** The identity row's line: the club's place and member count, or the count alone. */
    fun compactLine(state: ClubState): AppText? =
        state.membersText?.let { members ->
            state.view?.basic?.let(ClubTexts::place)?.let { place -> AppText.dotted(place, members) } ?: members
        }

    /**
     * What the identity row reads as (design D9): "Lone Peak Riders, Draper, Utah, 37 members", then an approved steward's "Verified domain
     * drapertrails.org, Steward of 14 trails" (clubs/trail-stewards).
     */
    fun identitySpoken(state: ClubState): AppText? =
        state.view?.basic?.displayName?.let { name ->
            val parts =
                listOfNotNull(
                    compactLine(state),
                    state.domain?.let { DomainText.description(it, state.organizationClass) },
                    state.stewardBadge,
                    state.staffOf,
                )
            AppText.joined(listOf(AppText.written(name)) + parts)
        }

    /** What the feed says with nothing in it. */
    val feedEmpty: AppText = AppText.named("club_feed_empty")

    /** The Member menu's switch for this club's feed. */
    val showMineHere: AppText = AppText.named("club_show_mine_here")

    /** The Member menu's switch for this club's member list, offered where the club shows its members. */
    val showMeToNonMembers: AppText = AppText.named("club_show_me_to_non_members")

    /** The question asked once on joining a club that shows its members, and its answers. */
    val listingAskTitle: AppText = AppText.named("club_listing_ask_title")

    fun listingAskBody(state: ClubState): AppText =
        AppText.named("club_listing_ask_body", AppText.written(state.view?.basic?.displayName.orEmpty()))

    val listingAskShow: AppText = AppText.named("club_listing_ask_show")
    val listingAskNotNow: AppText = AppText.named("club_listing_ask_not_now")

    /** A club goal's row in the This week card: "3,920 km · 1 day ahead · 38 joined". */
    fun goalRow(goal: ClubGoalView, today: LocalDate, units: UnitSystem): AppText = ClubGoalTexts.row(goal, today, units)

    /** A club goal's bar: its total as a share of the target. */
    fun goalShare(goal: ClubGoalView): Double = GoalTexts.share(goal.period)

    /** Where even pace stands on a club goal's bar on [today]; null outside its span. */
    fun goalPaceShare(goal: ClubGoalView, today: LocalDate): Double? = GoalTexts.paceShare(goal.period, today)

    /** A non-member's card's kicker: "December goal"; UIs set it in capitals. */
    fun visitorKicker(goal: ClubGoalView): AppText =
        AppText.named("club_goal_span_goal", GoalTexts.spanTitle(goal.record.start, goal.record.end))

    /** A non-member's card's line: "3,920 km · 1 day ahead". */
    fun visitorLine(goal: ClubGoalView, today: LocalDate, units: UnitSystem): AppText = ClubGoalTexts.line(goal, today, units)

    /** A non-member's card's foot: "From 41 members' activities. Join the club to take part." */
    fun visitorFrom(goal: ClubGoalView): AppText = AppText.count("club_goal_from_members", goal.contributors ?: 0)

    /** The This week card's strip for owners and admins with no goal in progress, and the Member menu's item. */
    val setGoal: AppText = AppText.named("club_goal_set")
    val newGoal: AppText = AppText.named("club_goal_new_title")

    /** A club goal row's button: Join, or Joined once the member has. */
    fun joinLabel(joined: Boolean): AppText = AppText.named(if (joined) "club_goal_joined_button" else "club_goal_join")

    /** The This week card's heading. */
    val weekHeading: AppText = AppText.named("club_week_heading")

    /** About's Members heading with the club's count: "Members (37)". */
    fun membersHeading(count: Int): AppText = AppText.named("club_members_heading", AppText.whole(count))

    /** The link under the first members to all of them: "All 37". */
    fun allMembers(count: Int): AppText = AppText.named("club_members_all", AppText.whole(count))

    /** Discussions' heading with how many threads are loaded: "Threads (6)". */
    fun threadsHeading(count: Int): AppText = AppText.named("club_threads_count_heading", AppText.whole(count))

    /** [event]'s day, on its own date in its own zone, as its date block shows it. */
    fun dayOf(event: ClubEventView): LocalDate = event.startsAt.toLocalDateTime(ClubEventTexts.zone(event)).date

    /**
     * The week line under the strip (design D3): "9 members · 14 activities · 412 km" for [total] in [sport], the distance left out for a
     * sport without one; null when nothing counted.
     */
    fun weekLine(total: ClubStatsTotal?, sport: String?, units: UnitSystem): AppText? {
        if (total == null || total.count <= 0) return null
        val members = AppText.count("club_stats_members", total.members)
        val activities = AppText.count("club_stats_activities", total.count)
        val distance =
            total.distance
                .takeIf { it > 0 && ClubStatSport.hasDistance(sport ?: ClubStatSport.RIDE) }
                ?.let {
                    StatText.distance(it.toDouble(), units, 0)
                }
        return AppText.dotted(listOfNotNull(members, activities, distance))
    }

    /** The week strip's days, Monday first, each day with one of [week]'s events ringed and named by them. */
    fun weekDays(week: ClubWeek): ImmutableList<WeekDay> {
        val marks =
            week.events.groupBy(::dayOf).mapValues { (_, events) -> checkNotNull(AppText.joined(events.map { AppText.written(it.name) })) }
        return WeekStrip.days(week.today, marks)
    }

    /**
     * What the strip reads as one element (design D9): "This week: events on Tuesday and Saturday, today is Thursday", or "This week: no
     * events, today is Thursday".
     */
    fun weekSpoken(week: ClubWeek): AppText {
        val days = week.events.map(::dayOf).distinct().sorted().map(WeekStrip::weekdayName)
        val today = WeekStrip.weekdayName(week.today)
        return AppText.joined(days)?.let { AppText.named("club_week_spoken", it, today) } ?: AppText.named("club_week_spoken_none", today)
    }

    /** A thread row's muted line under its title (design D5): the author and the start of the text, "Carol · Meet at the lot…". */
    fun threadLine(thread: ClubThreadView): AppText {
        val author = LabelText.shownName(thread.author)
        return threadWords(thread)?.let { AppText.dotted(author, AppText.written(it.text)) } ?: author
    }

    /**
     * What a thread row's line says of its text, on one line, with its mentions: coloured where the line holds them ([MentionText.within])
     * and never links, since the row opens the thread. Null for a thread with no text.
     */
    fun threadWords(thread: ClubThreadView): MentionText? =
        thread.text
            ?.takeIf { it.isNotBlank() }
            ?.let { text -> MentionText.of(text, thread.facets).let { it.copy(text = it.text.replace('\n', ' ')) } }

    /** The thread's reply count in its action row: "6", read "6 comments"; none at zero. */
    fun replies(comments: CommentsState): CardCount? = CommentsTexts.cardCount(comments.count)

    /** What the reply icon is read as when there are none. */
    val repliesLabel: AppText
        get() = CommentsTexts.title

    /** A thread row's trailing reply count, the number alone beside the reply icon. */
    fun replyCount(thread: ClubThreadView): AppText = AppText.whole(thread.replyCount)

    /**
     * What a thread row reads as (design D9): its title, "unread" when it is, then its author, replies and last activity, "Saturday's
     * route, unread, Carol, 3 replies, 5 minutes ago".
     */
    fun threadSpoken(thread: ClubThreadView, unread: Boolean, now: Instant, zone: TimeZone): AppText =
        AppText.joined(
            listOfNotNull(
                AppText.written(thread.title),
                unreadMark.takeIf { unread },
                ClubDiscussionTexts.badge(thread),
                LabelText.shownName(thread.author),
                ClubDiscussionTexts.replies(thread),
                ClubDiscussionTexts.lastActivity(thread, now, zone),
            ),
        ) ?: AppText.written(thread.title)

    /** What a screen reader says of an unread thread's row. */
    val unreadMark: AppText = AppText.named("club_thread_unread")

    /** The heading over a thread's replies (design D6), in place of the comments block's count: "Replies (3)". */
    fun repliesHeading(comments: CommentsState): AppText = AppText.named("club_thread_replies_heading", AppText.whole(comments.count))

    /** The thread page's reply field (design D6): "Reply to Carol's thread". */
    fun replyHint(thread: ClubThreadView): AppText = AppText.named("club_thread_reply_hint", LabelText.shownName(thread.author))
}
