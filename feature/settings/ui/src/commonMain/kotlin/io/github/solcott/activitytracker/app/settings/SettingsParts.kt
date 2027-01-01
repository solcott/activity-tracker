package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.Explanation
import io.github.solcott.activitytracker.app.ui.SaveWaitingNote
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanationGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.inExplanationGroup
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The pieces Settings' pages and its search results share (DESIGN.md "Strips", "Choices in a strip", "Explanations"), so a setting looks
 * the same wherever it is changed.
 */

/** Between the blocks of a settings page's column, which each group's own gap above it counts. */
internal val SettingsGap = 12.dp

/**
 * A group of rows on the page (ui/card-pages): [title] above it as its heading (none for a group that needs none), then [content]. Its gap
 * above leaves out the column's own [SettingsGap]; the [first] on a page takes none.
 */
@Composable
internal fun SettingsGroup(
    title: String?,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    help: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val top = if (first) 0.dp else (if (title != null) PageRhythm.SectionGap else PageRhythm.GroupGap) - SettingsGap
    AppGroup(modifier, title, help = help, top = top, inset = 0.dp, content = content)
}

/**
 * The signed-in account as Settings' account card and Account's identity card head it: the 48dp avatar beside [name] over the [handle], and
 * [summary] under them when there is one; [trailing] follows (the account card's chevron).
 */
@Composable
internal fun AccountHeader(
    avatar: String?,
    name: String,
    handle: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(avatar, name, 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(LabelText.name(name).string(), style = MaterialTheme.typography.titleMedium)
            LabelText.handleLine(handle)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        trailing()
    }
}

/** A group's row opening a page: [title] over [summary], and the chevron of a page link. */
@Composable
internal fun PageRow(title: String, summary: String?, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    AppListRow(
        title,
        modifier,
        summary = summary,
        onClick = onClick,
        selected = selected,
        placement = HighlightPlacement.Row,
        trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
    )
}

/**
 * A setting's switch in a group of rows, with what it does in one line and More ([explanation]); [note] (saving, sign in again) stands in
 * for the line while it applies.
 */
@Composable
internal fun SettingSwitch(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    explanation: ExplanationText?,
    note: AppText?,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        AppSwitchRow(title, checked, onCheckedChange, enabled = enabled, placement = HighlightPlacement.Row)
        SettingNote(explanation, note)
    }
}

/**
 * A choice in a group's strip ([AppSummaryStrip]): [title] over the chosen option ([summary], or none where [trailing] marks it), opening
 * to [options] as a list, each with its line, the current one [selected]. [about] says what the setting does over the choices, and [note]
 * (saving, why it can't change) and [explanation] go under them.
 */
@Composable
@Suppress("LongParameterList") // A strip's text, its choices and their state, and whether it's open.
internal fun ChoiceStrip(
    title: String,
    summary: String?,
    options: ImmutableList<ChoiceOption>,
    selected: String,
    enabled: Boolean,
    isOpen: Boolean,
    onToggle: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    note: AppText? = null,
    explanation: ExplanationText? = null,
    about: ExplanationText? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    AppSummaryStrip(title, summary, isOpen, onToggle, modifier, trailing = trailing) {
        about?.let { Explanation(it) }
        ChoiceOptions(options, selected, onSelect, enabled = enabled)
        if (note != null || explanation != null) SettingNote(explanation, note, inCard = false)
    }
}

/** Two short choices ([options]: Metric and Imperial) in one row: [title], an [AppChoiceRow], and [note] or the chosen one's line. */
@Composable
internal fun SegmentedSetting(
    title: String,
    options: ImmutableList<ChoiceOption>,
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    note: AppText?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(vertical = 12.dp)) {
        Text(title, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodyLarge)
        AppChoiceRow(
            options.map { it.title.string() }.toImmutableList(),
            options.indexOfFirst { it.key == selected },
            onSelect = { onSelect(options[it].key) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
        val line = note ?: options.firstOrNull { it.key == selected }?.line
        line?.let {
            Text(
                it.string(),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Under a setting: [note] while one applies (saving, sign in again), else its [explanation]; nothing when neither. In a group of rows it
 * leaves the row's 12dp bottom inset, less the 8dp a More link's own touch inset already adds below it ([inCard]); in an
 * [AppExplanationGroup] the group's More follows the rows instead, so the line keeps the whole inset.
 */
@Composable
internal fun SettingNote(explanation: ExplanationText?, note: AppText?, modifier: Modifier = Modifier, inCard: Boolean = true) {
    val ownMore = note == null && explanation?.more != null && !inExplanationGroup
    val bottom = if (!inCard) 0.dp else if (ownMore) 4.dp else 12.dp
    when {
        note != null ->
            Text(
                note.string(),
                modifier.padding(bottom = bottom),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        explanation != null -> Explanation(explanation, modifier.padding(bottom = bottom))
    }
}

/** That the page's last change is still waiting to upload ([SettingsTexts.saveWaiting]), muted, as the page's other notes. */
@Composable
internal fun SaveWaitingNote(modifier: Modifier = Modifier) {
    SaveWaitingNote(SettingsTexts.saveWaiting, modifier)
}
