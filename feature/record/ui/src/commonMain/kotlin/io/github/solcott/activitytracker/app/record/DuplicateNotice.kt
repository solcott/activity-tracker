package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableList

/**
 * Why an activity looks like a duplicate ("Already in your log: Blue Hole · 2024-05-12 10:02 · Garmin Descent Mk3") and what to do with it.
 * [inFileNumber] numbers the activity [DuplicateInfo.inBatchIndex] names, as the list shows it. Combine is left out, with the reason, while
 * the logged activity is still uploading. What it says is `ImportActivityTexts`'.
 */
@Composable
internal fun DuplicateWarning(
    info: DuplicateInfo,
    onAction: (DuplicateAction) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    inFileNumber: Int? = info.inBatchIndex?.plus(1),
    onCompare: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // A status, not a failure (The Status Is Ink Rule): ink muted after an icon.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PlatformIcon(AppIcon.Info, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                ImportActivityTexts.duplicateWarning(info, inFileNumber).string(),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            onCompare?.let { CompareLink(it, enabled = enabled) }
        }
        val actions = ImportActivityTexts.duplicateChoices(info).map { it.action }
        AppSegmentedControl(
            actions.map { actionLabel(it) }.toImmutableList(),
            selected = actions.indexOf(info.action),
            onSelect = { onAction(actions[it]) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
        ImportActivityTexts.duplicateExplained(info)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A single file's activity: the search of the athlete's log while it runs, then what to do if the activity is already there. */
@Composable
internal fun PreviewDuplicate(state: ImportActivityState, preview: ImportPreview, modifier: Modifier = Modifier) {
    DuplicatesBanner(
        ImportActivityTexts.duplicateBanner(state),
        state.duplicateCheck,
        modifier,
        onRetry = { state.eventSink(ImportActivityEvent.RetryDuplicateCheck) },
    )
    preview.duplicate?.let { duplicate ->
        DuplicateWarning(
            duplicate,
            { state.eventSink(ImportActivityEvent.DuplicateActionChanged(0, it)) },
            !state.saving,
            modifier,
            onCompare = { state.eventSink(ImportActivityEvent.OpenCompare(0)) },
        )
    }
}

/**
 * Above a logbook's dives, or a single file's preview: [banner] (how many are duplicates, or that the search for them is running or
 * failed), with [onRetry] to search again after a failure (feed/import-duplicates).
 */
@Composable
internal fun DuplicatesBanner(banner: AppText?, check: DuplicateCheck, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    if (banner == null) return
    val retry = onRetry?.takeIf { ImportActivityTexts.offersRetry(check) }
    AppBanner(
        AppBannerTone.Error,
        modifier,
        action = retry?.let { { AppTextButton(onClick = it) { Text(ImportActivityTexts.retry.string()) } } },
    ) {
        Text(banner.string())
    }
}

@Composable internal fun actionLabel(action: DuplicateAction): String = ImportActivityTexts.action(action).string()

/**
 * What to do with [duplicate]: its choices as a segmented control, or, at large text where they don't fit one row, a menu chip naming the
 * current one (the batch's duplicate cards and Compare's bar).
 */
@Composable
internal fun DuplicateActionChoice(
    duplicate: DuplicateInfo,
    onAction: (DuplicateAction) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val actions = ImportActivityTexts.duplicateChoices(duplicate).map { it.action }
    val labels = actions.map { actionLabel(it) }.toImmutableList()
    val chosen = actions.indexOf(duplicate.action).coerceAtLeast(0)
    if (isLargeText()) {
        AppMenuChip(
            labels[chosen],
            selected = true,
            items = labels.mapIndexed { i, label -> AppMenuItem(label, checked = i == chosen) { onAction(actions[i]) } }.toImmutableList(),
        )
    } else {
        AppSegmentedControl(labels, chosen, { onAction(actions[it]) }, modifier = modifier, enabled = enabled)
    }
}
