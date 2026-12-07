package io.github.solcott.activitytracker.app.activitylist

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.CardPreviewData
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW

/** One choice of what a feed card shows under its map and photos: a [CardPreview] token, or null for automatic, with its name. */
@Immutable data class CardPreviewOption(val choice: String?, val label: AppText)

/** One run on a ski day's card: "Run 3" and "1:42 · 412 m". */
@Immutable data class CardRunRow(val label: AppText, val value: AppText)

/**
 * What an activity's feed card shows under its map and photos (feed/feed-cards), chosen once for the shared and the native card: a ski
 * day's runs, its laps' splits, a dive's depth, or nothing more. The map and photos always show when the activity has them; this is what
 * follows. The athlete may choose ([ActivityRecord.cardPreview]); a choice the activity has nothing for, or none, shows the first of runs,
 * splits and depth it has.
 */
object CardPreviews {
    /** The previews [record] (as the viewer was served it) has something for, in the order pickers list them; empty without any. */
    fun available(record: ActivityRecord): List<String> = buildList {
        // A ski day's run laps are its runs: listed by name before their speeds.
        if (!record.skiRuns.isNullOrEmpty()) add(CardPreview.RUNS)
        if (lapSpeeds(record) != null) add(CardPreview.SPLITS)
        if (depth(record) != null) add(CardPreview.DEPTH)
    }

    /**
     * The preview the card shows: the athlete's choice when the activity has something for it, else the first it has, else
     * [CardPreview.NONE].
     */
    fun shown(record: ActivityRecord): String {
        val available = available(record)
        val chosen = record.cardPreview
        return when {
            chosen == CardPreview.NONE -> CardPreview.NONE
            chosen != null && chosen in available -> chosen
            else -> available.firstOrNull() ?: CardPreview.NONE
        }
    }

    /**
     * The choices the activity form offers for [record]: automatic, each preview it has something for, and none; empty when it has none,
     * when there's nothing to choose.
     */
    fun options(record: ActivityRecord): List<CardPreviewOption> {
        val available = available(record)
        if (available.isEmpty()) return emptyList()
        return listOf(CardPreviewOption(null, AppText.named("card_preview_auto"))) +
            (available + CardPreview.NONE).map { CardPreviewOption(it, label(it)) }
    }

    /** A [CardPreview]'s name in the picker. */
    fun label(choice: String): AppText =
        when (choice) {
            CardPreview.SPLITS -> AppText.named("card_preview_splits")
            CardPreview.DEPTH -> AppText.named("card_preview_depth")
            CardPreview.RUNS -> AppText.named("card_preview_runs")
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
}
