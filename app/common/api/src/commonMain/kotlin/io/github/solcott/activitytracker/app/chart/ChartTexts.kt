package io.github.solcott.activitytracker.app.chart

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import kotlinx.collections.immutable.persistentListOf

/** What a [LineChart] says about where its line breaks ([ChartBreakMark]), for every UI (dev/shared-display-text). */
object ChartTexts {
    /** A pause's label: "Paused 4:12". */
    fun paused(seconds: Int): AppText = AppText.named("chart_paused", time(seconds))

    /**
     * A channel's dropout's label, by the channel's name (`heart_rate`, `power`, `cadence`, `speed`): "No heart rate", or "No data" for a
     * channel without its own.
     */
    fun noSignal(channel: String): AppText = AppText.Named("chart_no_signal_$channel", fallback = AppText.named("chart_no_data"))

    /** A break's readout while the scrub is inside it: its [label] and when, "Paused 4:12 · 56:20–1:00:32". */
    fun breakReadout(label: AppText, from: Int, to: Int): AppText = AppText.named("chart_break_readout", label, time(from), time(to))

    /** A break as a screen reader hears it, one sentence: "Paused 4:12 from 56:20 to 1:00:32." */
    fun breakSpoken(label: AppText, from: Int, to: Int): AppText = AppText.named("chart_break_spoken", label, time(from), time(to))

    /**
     * One label for a cluster of [breaks] too close to label apart: how many and their total length, "3 pauses · 6:40", or "3 gaps" when
     * any of them isn't a pause.
     */
    fun breakCluster(breaks: List<ChartBreakMark>): AppText {
        val seconds = breaks.sumOf { (it.to - it.from).toInt() }
        val name = if (breaks.all { it.paused }) "chart_pauses" else "chart_gaps"
        return AppText.Plural(name, breaks.size, persistentListOf(AppText.whole(breaks.size), time(seconds)))
    }

    private fun time(seconds: Int): AppText = AppText.written(StatText.duration(seconds.toLong()))
}
