package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A titled group of [AppListRow]s, like a section of Settings: the page's group heading ([AppGroupHeader]) over plain rows. [content]
 * stacks top to bottom and may also hold other controls (an [AppChoiceRow]), padded by the caller.
 */
@Composable
fun AppListSection(title: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()) {
        title?.let { AppListSectionTitle(it, Modifier.padding(horizontal = 16.dp)) }
        content()
    }
}

/**
 * An [AppListSection]'s heading on its own, for a list that lays its sections out as items (a month of a batch): [AppGroupHeader] over rows
 * whose own height keeps some of its gap. [modifier] insets it where the list's rows are inset.
 */
@Composable
fun AppListSectionTitle(text: String, modifier: Modifier = Modifier, top: Dp = PageRhythm.SectionGap) {
    AppGroupHeader(text, modifier, top = top, inset = 0.dp, gap = AppListHeaderGap)
}

/**
 * One row of a list: a [title] with an optional [summary] of its current value. With [onClick] it opens something. [trailing] holds a
 * control or the chevron of a row that opens a page. [selected] marks the row whose page shows beside the list. [placement] is `Gutter` in
 * a list spanning the window, `Row` for a row of a group (DESIGN.md "Card rows") and `Bleed` for one in a padded column. A row holding a
 * switch is [AppSwitchRow]. A [destructive] row (Delete club) sets its title in the error colour.
 */
@Composable
fun AppListRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    placement: HighlightPlacement = HighlightPlacement.Gutter,
    destructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListRowLayout(
        title,
        summary,
        enabled,
        clickable = onClick != null && enabled,
        placement,
        modifier
            .fillMaxWidth()
            .highlight(selected = selected, placement = placement)
            .semantics { this.selected = selected }
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier),
        destructive = destructive,
    ) {
        trailing?.invoke()
    }
}

/**
 * An [AppListRow] holding a switch: the whole row toggles [checked] and reads as one switch, the [AppSwitch] trailing (DESIGN.md "Lists").
 */
@Composable
fun AppSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    placement: HighlightPlacement = HighlightPlacement.Gutter,
) {
    ListRowLayout(
        title,
        summary,
        enabled,
        clickable = enabled,
        placement,
        modifier
            .fillMaxWidth()
            .highlight(placement = placement)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        AppSwitch(checked, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * The layout [AppListRow] and [AppSwitchRow] share: [title] over [summary], then [trailing], on [modifier] (the row's highlight and what a
 * tap does), inset as a [clickable] row's highlight at its [placement] is and dimmed unless [enabled].
 */
@Composable
@Suppress("LongParameterList") // The row's text, its state, and where its highlight sits.
private fun ListRowLayout(
    title: String,
    summary: String?,
    enabled: Boolean,
    clickable: Boolean,
    placement: HighlightPlacement,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    trailing: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .highlightInset(clickable = clickable, placement = placement)
            .heightIn(min = ROW_MIN_HEIGHT)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (destructive) colors.error else colors.onSurface, style = MaterialTheme.typography.bodyLarge)
            summary?.let { Text(it, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
        }
        trailing()
    }
}

/** A row's content height at least: with the inset, Material's 56dp one-line list item, so a row with a switch is no taller. */
private val ROW_MIN_HEIGHT = 40.dp

private const val DISABLED_ALPHA = 0.38f
