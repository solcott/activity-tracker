package io.github.solcott.activitytracker.app.activitylist

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.CardPreviewData
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import kotlinx.collections.immutable.persistentListOf

/** One choice of what a feed card shows under its map and photos: a [CardPreview] token, or null for automatic, with its name. */
@Immutable data class CardPreviewOption(val choice: String?, val label: AppText)

/** One run on a ski day's card: "Run 3" and "1:42 · 412 m". */
@Immutable data class CardRunRow(val label: AppText, val value: AppText)

/**
 * Which picture an activity shows from its own data (feed/effort-pictures), chosen once for its feed card and its page, shared and native:
 * the athlete's choice ([ActivityRecord.cardPreview]) when it has something for it, else the first it has. It is chosen from what the
 * viewer was served, so a kind hidden from them falls through to the next. The route and photos always show when the activity has them.
 */
object CardPreviews {
    /** What a card with a route shows under its figures unless the athlete chose otherwise (feed/feed-cards). */
    private val UNDER_A_ROUTE = persistentListOf(CardPreview.RUNS, CardPreview.SPLITS, CardPreview.DEPTH)

    /**
     * The pictures [record] (as the viewer was served it, its ticks summing up as [ticks]) has something for, in the order they are chosen:
     * the most particular to its sport first, and heart rate, which nearly everything has, last.
     */
    fun available(record: ActivityRecord, ticks: TickSummary? = null): List<String> = buildList {
        if (!record.setPreview.isNullOrEmpty()) add(CardPreview.SETS)
        if (lengths(record) != null) add(CardPreview.LENGTHS)
        if (climbs(ticks) != null) add(CardPreview.ROUTES)
        // A ski day's run laps are its runs before they are splits.
        if (!record.skiRuns.isNullOrEmpty()) add(CardPreview.RUNS)
        if (depth(record) != null) add(CardPreview.DEPTH)
        if (lapSpeeds(record) != null) add(CardPreview.SPLITS)
        if (profile(record.powerProfile, record.elapsedTime) != null) add(CardPreview.POWER)
        if (profile(record.heartRateProfile, record.elapsedTime) != null) add(CardPreview.HEART_RATE)
    }

    /** What the feed card shows: the athlete's choice, [CardPreview.NONE] included, else [automatic]. */
    fun shown(record: ActivityRecord, ticks: TickSummary? = null): String =
        if (record.cardPreview == CardPreview.NONE) CardPreview.NONE else pictured(record, ticks)

    /** What the activity page shows: as [shown], but None is about the card alone, so the page still shows the first it has. */
    fun pictured(record: ActivityRecord, ticks: TickSummary? = null): String {
        val available = available(record, ticks)
        return record.cardPreview?.takeIf { it in available } ?: automatic(record, available)
    }

    /** The first of [available], or with a route the first that says something its map doesn't. */
    private fun automatic(record: ActivityRecord, available: List<String>): String =
        (if (record.polyline == null) available.firstOrNull() else UNDER_A_ROUTE.firstOrNull { it in available }) ?: CardPreview.NONE

    /**
     * The choices the activity form offers for [record]: automatic, each picture it has something for, and none; empty when it has none,
     * when there's nothing to choose.
     */
    fun options(record: ActivityRecord, ticks: TickSummary? = null): List<CardPreviewOption> {
        val available = available(record, ticks)
        if (available.isEmpty()) return emptyList()
        return listOf(CardPreviewOption(null, AppText.named("card_preview_auto"))) +
            (available + CardPreview.NONE).map { CardPreviewOption(it, label(it)) }
    }

    /** A [CardPreview]'s name, over the picture and in the picker. */
    fun label(choice: String): AppText =
        when (choice) {
            CardPreview.SETS -> AppText.named("card_preview_sets")
            CardPreview.LENGTHS -> AppText.named("card_preview_lengths")
            CardPreview.ROUTES -> AppText.named("card_preview_routes")
            CardPreview.SPLITS -> AppText.named("card_preview_splits")
            CardPreview.DEPTH -> AppText.named("card_preview_depth")
            CardPreview.RUNS -> AppText.named("card_preview_runs")
            CardPreview.POWER -> AppText.named("card_preview_power")
            CardPreview.HEART_RATE -> AppText.named("card_preview_heart_rate")
            else -> AppText.named("card_preview_none")
        }

    /** The laps' speeds when there are at least [CardPreviewData.MIN_LAPS], at most the lexicon's; null otherwise. */
    internal fun lapSpeeds(record: ActivityRecord): List<Long>? =
        record.lapSpeeds?.take(ActivityRecord.MAX_PREVIEW)?.takeIf { it.size >= CardPreviewData.MIN_LAPS && it.any { s -> s > 0 } }

    /** The depth line when it has at least [CardPreviewData.MIN_DEPTH_POINTS] and goes below the surface; null otherwise. */
    internal fun depth(record: ActivityRecord): List<Long>? =
        record.depthProfile?.take(ActivityRecord.MAX_PREVIEW)?.takeIf {
            it.size >= CardPreviewData.MIN_DEPTH_POINTS && it.any { d -> d > 0 } && record.elapsedTime > 0
        }

    /** The swim's lengths, when any took time; null otherwise. */
    internal fun lengths(record: ActivityRecord): List<Int>? =
        record.lengthTimes?.take(ActivityRecord.MAX_LENGTH_TIMES)?.takeIf { times -> times.any { it > 0 } }

    /** The climbs whose grade this app can place, in order; null without any. */
    internal fun climbs(ticks: TickSummary?): List<ClimbResult>? =
        ticks?.climbs?.filter { GradeScale.index(it.gradeSystem, it.grade) != null }?.ifEmpty { null }

    /** A heart rate or power profile with enough readings for a line; null otherwise. */
    internal fun profile(values: List<Int>?, elapsed: Long): List<Int>? = values?.takeIf {
        elapsed > 0 && it.count { value -> value > 0 } >= CardPreviewData.MIN_PROFILE_PARTS
    }
}
