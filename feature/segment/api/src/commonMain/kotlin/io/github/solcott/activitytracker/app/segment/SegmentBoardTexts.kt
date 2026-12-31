package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.boards.RowGap
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.WeightConversions
import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardWeightClass
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.math.roundToInt

/**
 * What a segment's leaderboard and Mayors board offer and say (segments/segment-leaderboards, segments/segment-mayors,
 * segments/leaderboard-brackets, dev/shared-display-text): each choice's options and labels, and an entry's day and count.
 */
object SegmentBoardTexts {
    /** Who is Mayor, in one line under the Mayors board's choices (segments/segment-mayors), on an empty board too. */
    val mayorsExplained: AppText = AppText.named("mayors_explained")

    /**
     * The date range of either board, a [BoardPeriod] value [chosen], among every range (today first, all time last), marked while it isn't
     * the board's own [default].
     */
    fun period(chosen: String, default: String): BoardChoice =
        BoardChoice.of(BoardPeriod.all, chosen, narrows = chosen != default, label = RankBoardTexts::periodLabel)

    /**
     * The board's type [board] among [boards], the types the viewer may choose, as a menu; null while there is no type or only one, since
     * the page already says what the segment is.
     */
    fun type(board: String?, boards: List<String>): BoardChoice? {
        if (board == null || boards.size < 2) return null
        return BoardChoice.of(boards, board, narrows = true, label = ::boardLabel)
    }

    /** A board type's label: its sport's name, or "E-bike" for [SegmentBoard.E_BIKE]. */
    fun boardLabel(board: String): AppText =
        if (board == SegmentBoard.E_BIKE) AppText.named("leaderboard_board_ebike") else LabelText.sport(board)

    /** The day of a leaderboard entry's effort. */
    fun effortDay(entry: LeaderboardEntry): AppText = DateText.isoDate(entry.effort.startedOn)

    /** "Race" after [entry]'s date when its effort is a race effort the viewer may know as one; null otherwise. */
    fun raceMark(entry: LeaderboardEntry): AppText? = RankBoardTexts.raceMark.takeIf { entry.race == true }

    /** A leaderboard entry's time, in the clock form of a stat ("3:50"), or its best lap to the tenth on a ranked track ("2:58.1"). */
    fun time(entry: LeaderboardEntry): AppText = AppText.written(EffortTexts.time(entry.effort))

    /**
     * A leaderboard entry's day line: the day of its effort, with the session's laps after it on a ranked track's board ("May 31 · 18
     * laps", segments/lap-tracks).
     */
    fun day(entry: LeaderboardEntry): AppText {
        val laps = entry.effort.lapCount?.takeIf { entry.effort.bestLapMs != null } ?: return effortDay(entry)
        return AppText.dotted(effortDay(entry), TrackTexts.laps(laps))
    }

    /** "Reached" the day a Mayors entry reached its count, led by "Mayor" for the board's first ("Mayor · Reached Nov 3"). */
    fun reached(entry: MayorEntry): AppText =
        DateText.isoDate(entry.reachedOn).let { day ->
            if (entry.rank == 1) AppText.named("mayors_reached_mayor", day) else RankBoardTexts.reached(day)
        }

    /** A Mayors entry's count: "14 efforts". */
    fun efforts(entry: MayorEntry): AppText = efforts(entry.efforts)

    /** A count of efforts: "14 efforts", grouped from a thousand (ui/number-format). */
    fun efforts(count: Int): AppText = AppText.count("mayor_efforts", count)

    /** The word after a count of efforts drawn on its own, as the winner's band draws it: "efforts". */
    fun effortsUnit(count: Int): AppText = AppText.plural("mayor_efforts_unit", count.toLong())
}

/**
 * What a board says of a gap to its top (segments/segment-leaderboards, segments/segment-mayors, segments/race-boards): each listed row's
 * under its time, and the pinned "Your place" bar's.
 */
object BoardGapTexts {
    /**
     * How far a leaderboard time is behind the board's first, [seconds] apart: "51 s behind 1st" under a minute, else in a time's clock
     * form, "1:05 behind 1st".
     */
    fun behindFirst(seconds: Long): AppText = behindFirstSeconds(seconds)

    /** How far [own]'s time or best lap is behind [first]'s: [behindFirst], or to the tenth on a best-lap board ("3.4 s behind 1st"). */
    fun behindFirst(own: LeaderboardEntry, first: LeaderboardEntry): AppText {
        val ownLap = own.effort.bestLapMs
        val firstLap = first.effort.bestLapMs
        return if (ownLap != null && firstLap != null)
            LapTimeFormat.behindFirst(ownLap.toLong() / TENTH * TENTH - firstLap.toLong() / TENTH * TENTH)
        else behindFirstSeconds(own.effort.elapsed - first.effort.elapsed)
    }

    /** A listed row's gap to the board's [first] entry, under its time or best lap; null for a row level with it. */
    fun row(entry: LeaderboardEntry, first: LeaderboardEntry): RowGap? {
        val lap = entry.effort.bestLapMs
        val firstLap = first.effort.bestLapMs
        return if (lap != null && firstLap != null) lapRow(lap.toLong() / TENTH * TENTH - firstLap.toLong() / TENTH * TENTH)
        else row(entry.effort.elapsed - first.effort.elapsed)
    }

    private fun lapRow(millis: Long): RowGap? =
        if (millis > 0) RowGap(gap(LapTimeFormat.format(millis)), LapTimeFormat.behindFirst(millis)) else null

    /** A listed row's gap [seconds] behind first ("+0:15", "+1:02:05"); null while level. */
    fun row(seconds: Long): RowGap? = if (seconds > 0) RowGap(gap(StatText.duration(seconds)), behindFirstSeconds(seconds)) else null

    private fun gap(behind: String): AppText = AppText.named("board_gap", AppText.written(behind))

    private const val TENTH = 100L

    private fun behindFirstSeconds(seconds: Long): AppText =
        if (seconds < SECONDS_PER_MINUTE) AppText.named("leaderboard_behind_first_seconds", AppText.written(seconds.toString()))
        else AppText.named("leaderboard_behind_first", AppText.written(StatText.duration(seconds)))

    /** What it takes to be Mayor, [count] more efforts: "8 more efforts to be Mayor". */
    fun moreToBeMayor(count: Int): AppText = AppText.count("mayors_more_to_be_mayor", count)
}

/**
 * The age, weight and gender brackets a segment's leaderboard and Mayors board offer (segments/leaderboard-brackets,
 * dev/shared-display-text): each with every athlete first, and the chosen bracket marked as narrowing the board.
 */
object LeaderboardBracketTexts {
    /** Every age, or a [LeaderboardAgeGroup] value [chosen]: `0-19` is "19 and under", `75+` "75 and over". */
    fun ageGroup(chosen: String?): BoardChoice =
        BoardChoice.orAll(AppText.named("leaderboard_age_all"), LeaderboardAgeGroup.all, chosen) { group ->
            val (from, to) = boundsOf(group)
            when {
                to == null -> AppText.named("leaderboard_age_over", whole(from))
                from == 0 -> AppText.named("leaderboard_age_under", whole(to))
                else -> AppText.named("leaderboard_age_range", whole(from), whole(to))
            }
        }

    /**
     * Every weight, or a [LeaderboardWeightClass] value [chosen], in [units]. A class is whole kilograms, so in pounds each bound is its
     * kilogram bound converted and rounded, and a class ends a pound before the next one starts.
     */
    fun weightClass(chosen: String?, units: UnitSystem): BoardChoice {
        val imperial = units == UnitSystem.Imperial
        val unit = if (imperial) "lb" else "kg"
        fun bound(kg: Int): Int =
            if (imperial) (kg * WeightConversions.GRAMS_PER_KG / WeightConversions.GRAMS_PER_POUND).roundToInt() else kg
        return BoardChoice.orAll(AppText.named("leaderboard_weight_all"), LeaderboardWeightClass.all, chosen) { weightClass ->
            val (from, to) = boundsOf(weightClass)
            when {
                to == null -> AppText.named("leaderboard_weight_over_$unit", whole(bound(from)))
                from == 0 -> AppText.named("leaderboard_weight_under_$unit", whole(bound(to + 1)))
                else -> AppText.named("leaderboard_weight_range_$unit", whole(bound(from)), whole(bound(to + 1) - 1))
            }
        }
    }

    /** Every gender, or a [LeaderboardGender] value [chosen]. */
    fun gender(chosen: String?): BoardChoice =
        BoardChoice.orAll(AppText.named("leaderboard_gender_all"), LeaderboardGender.all, chosen) {
            AppText.named(
                when (it) {
                    LeaderboardGender.FEMALE -> "leaderboard_gender_female"
                    LeaderboardGender.MALE -> "leaderboard_gender_male"
                    else -> "leaderboard_gender_non_binary"
                },
            )
        }

    /** A bound of a bracket: a label, never grouped. */
    private fun whole(value: Int): AppText = AppText.written(value.toString())

    /** A bracket token's bounds: `55-64` is 55 to 64, `75+` is 75 with no upper bound. */
    private fun boundsOf(token: String): Bounds =
        if (token.endsWith("+")) Bounds(token.dropLast(1).toInt(), null)
        else token.split('-').let { (from, to) -> Bounds(from.toInt(), to.toInt()) }

    /** A bracket's bounds, [to] null for the last bracket, which has none. */
    private data class Bounds(val from: Int, val to: Int?)
}

/** What the starred segments list says (segments/segment-favorites, dev/shared-display-text). */
object StarredSegmentsTexts {
    /**
     * A starred segment's line under its name: what it is and, unless active, its status ("Ride", "Ride · Archived"), over its [length].
     */
    fun line(segment: SegmentView): AppText = SegmentPageTexts.heading(segment)

    /** What colours a starred segment's line: its trail rating, or none when unrated. */
    fun rating(segment: SegmentView): TrailRating? = TrailRating.of(segment)

    /** A starred segment's length under its type ("1.60 km"). */
    fun length(segment: SegmentView, units: UnitSystem): AppText = StatText.distance(segment.distanceMeters.toDouble(), units)

    /**
     * The athlete's own best on a starred segment ("6:32", or a ranked track's best lap, "56.2"); null with none, and where nobody is
     * ranked. Only the effort the AppView marks as their best is one.
     */
    fun best(segment: SegmentView): AppText? =
        segment.viewer?.best?.takeIf { segment.ranksEfforts && it.best == true }?.let { AppText.written(EffortTexts.time(it)) }

    /** The words under [best], or "No time yet" in its place on a segment that ranks efforts; null where nobody is ranked. */
    fun bestLabel(segment: SegmentView): AppText? =
        when {
            !segment.ranksEfforts -> null
            best(segment) == null -> AppText.named("starred_segment_no_time")
            segment.track != null -> AppText.named("starred_segment_best_lap")
            else -> AppText.named("starred_segment_best")
        }

    /** What a star's button is read as: Unstar with its [segment]'s name, or "Unstar segment" for one that is gone. */
    fun unstar(segment: SegmentView?): AppText =
        segment?.let { AppText.named("segment_unstar_named", AppText.written(it.currentName)) } ?: AppText.named("segment_unstar")

    /** A starred segment's line: its length in [units] and its type ("1.6 km · Ride", "1.2 km · Ski lift"). */
    fun summary(segment: SegmentView, units: UnitSystem): AppText =
        AppText.dotted(
            StatText.distance(segment.distanceMeters.toDouble(), units),
            SegmentTexts.type(segment.record.sport, segment.record.kind, segment.track),
        )
}
