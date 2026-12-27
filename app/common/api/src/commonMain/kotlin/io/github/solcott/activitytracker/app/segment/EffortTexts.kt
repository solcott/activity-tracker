package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.NotRanked
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * What an effort's row says, on the segment page and the activity page alike (segments/segment-efforts, dev/shared-display-text): its date,
 * time, marks and why leaderboards don't rank it.
 */
@Suppress("TooManyFunctions") // One for each thing a row can say, and the marks' own pieces.
object EffortTexts {
    /** The effort's `YYYY-MM-DD` date written out, the label a segment page gives it ([DateText.isoDate]). */
    fun date(effort: EffortView): AppText = DateText.isoDate(effort.startedOn)

    /**
     * How long it took, `m:ss` or `h:mm:ss`; on a lap track (segments/lap-tracks) its best lap to the tenth when the AppView served one,
     * else its time on the track ([TrackTexts.value]).
     */
    fun time(effort: EffortView): String = if (TrackTexts.isTrack(effort)) TrackTexts.value(effort) else StatText.duration(effort.elapsed)

    /** A lap track effort's laps and time on the track beside [time] ("18 laps · 51:02 on track"); null for any other effort. */
    fun track(effort: EffortView): AppText? = if (TrackTexts.isTrack(effort)) TrackTexts.detail(effort) else null

    /**
     * An activity's effort's marks, in order (segments/segment-efforts): what it was to its athlete on its day (segments/personal-marks),
     * the time a PR gained, then its leaderboard place; empty when there's nothing to say.
     */
    fun marks(effort: EffortView): ImmutableList<EffortMark> =
        listOfNotNull(personalMark(effort), gain(effort), place(effort)).toImmutableList()

    /**
     * An effort's marks on its segment's own page: Best on the athlete's fastest, PR on any other that was one on its day, never both, then
     * its leaderboard place.
     */
    fun marksOnSegment(effort: EffortView): ImmutableList<EffortMark> {
        val record =
            when {
                effort.best == true -> EffortMark(EffortMarkKind.Solid, AppText.named("segment_best"))
                isPr(effort) -> pr(EffortMarkKind.Quiet)
                else -> null
            }
        return listOfNotNull(record, place(effort)).toImmutableList()
    }

    /** Whether it was a PR on its day. */
    fun isPr(effort: EffortView): Boolean = effort.personalMark == PersonalMark.PR

    /** Whether it was its athlete's first there. */
    fun isFirstTime(effort: EffortView): Boolean = effort.personalMark == PersonalMark.FIRST_TIME

    /** Whether its leaderboard place is in the top 3. */
    fun onPodium(effort: EffortView): Boolean = effort.rank?.let { it in 1..PODIUM } == true

    private fun pr(kind: EffortMarkKind) = EffortMark(kind, AppText.named("segment_pr"), spoken = AppText.named("segment_pr_spoken"))

    private fun personalMark(effort: EffortView): EffortMark? =
        when (effort.personalMark) {
            PersonalMark.PR -> pr(EffortMarkKind.Solid)
            PersonalMark.FIRST_TIME -> EffortMark(EffortMarkKind.Muted, AppText.named("segment_first_time"))
            PersonalMark.SECOND_BEST -> EffortMark(EffortMarkKind.Muted, AppText.named("segment_second_best"))
            PersonalMark.THIRD_BEST -> EffortMark(EffortMarkKind.Muted, AppText.named("segment_third_best"))
            else -> null
        }

    /** "12 s faster", or "1:05 faster" from a minute; to the tenth on a lap track, as its best lap is. */
    private fun gain(effort: EffortView): EffortMark? {
        val gain = effort.gainMs?.toLong()?.takeIf { isPr(effort) && it > 0 } ?: return null
        val seconds = gain / MS_PER_SECOND
        val track = TrackTexts.isTrack(effort)
        val amount = if (track) LapTimeFormat.format(gain) else if (seconds < SECONDS_PER_MINUTE) "$seconds" else StatText.duration(seconds)
        val short = seconds < SECONDS_PER_MINUTE
        return EffortMark(
            EffortMarkKind.Muted,
            AppText.named(if (short) "segment_gain_seconds" else "segment_gain", AppText.written(amount)),
            spoken =
                if (track && short) AppText.named("segment_gain_seconds_spoken", AppText.written(amount))
                else AppText.named("segment_gain", StatText.spokenDuration(seconds)),
        )
    }

    /** "2nd overall", in the top 10. */
    private fun place(effort: EffortView): EffortMark? =
        rank(effort)?.let {
            EffortMark(if (onPodium(effort)) EffortMarkKind.Podium else EffortMarkKind.Place, AppText.named("segment_place_overall", it))
        }

    /** Its place in the top 10 as an ordinal ("3rd"); null outside it. */
    fun rank(effort: EffortView): AppText? =
        effort.rank?.takeIf { it in 1..TOP_RANKS }?.let { AppText.named("segment_rank_ordinals_${it - 1}") }

    /** Why leaderboards don't rank it ([NotRanked]); null when they do, or for a reason this app doesn't know. */
    fun notRanked(effort: EffortView): AppText? =
        when (effort.notRanked) {
            NotRanked.HIDDEN -> AppText.named("segment_not_ranked_hidden")
            NotRanked.EXCLUDED -> AppText.named("segment_not_ranked_excluded")
            NotRanked.IMPLAUSIBLE -> AppText.named("segment_not_ranked_implausible")
            else -> null
        }

    /** "E-bike" for an e-bike ride's effort; null otherwise. */
    fun eBike(effort: EffortView): AppText? = if (effort.eBike == true) AppText.named("segment_ebike") else null

    /** Its segment's status when it isn't active, for a row that shows it ([PlaceTexts.status]). */
    fun status(effort: EffortView): AppText? = PlaceTexts.status(effort.segment.status)

    private const val TOP_RANKS = 10
    private const val PODIUM = 3
    private const val MS_PER_SECOND = 1_000L
    private const val SECONDS_PER_MINUTE = 60L
}
