package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.sport.SportTypeGroup
import io.github.solcott.activitytracker.app.sport.nestsIn
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChipIconSize
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.type_picker_toggle_sport
import io.github.solcott.activitytracker.data.sport.SportCategory
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The type pickers' list: a sticky header per category, then a row per type, with a sub-sport indented under its sport. A sport with
 * sub-sports under it collapses: they show only while its token is in [expanded] or [expandAll] is set, and a chevron before the row's
 * [trailing] content toggles it through [onToggleExpanded]. A sub-sport filed away from its sport (Indoor Row under Gym) always shows as a
 * top-level row.
 *
 * A collapsed sport names the sub-sport [hiddenChoice] returns for it under its label, so a single choice never hides without a trace. A
 * multi-select picker marks a partly selected sport with its own tri-state checkbox in [trailing] instead, collapsed or not.
 * [onCategoryClick] makes the header clickable, and [categoryTrailing] draws at its end.
 *
 * Given [openCategories], the list folds to a row per category instead of a sticky header over its types: a category's types show only
 * while it is in [openCategories] or [expandAll] is set, and clicking its row (a chevron leads it) toggles it through
 * [onToggleCategoryOpen], so [onCategoryClick] is ignored; [categoryTrailing] still draws at the row's end, and takes its own clicks.
 */
@Suppress("LongParameterList") // Slots, as a composable takes them; detekt only exempts @Composable functions.
fun LazyListScope.sportTypeList(
    groups: ImmutableList<SportTypeGroup>,
    expanded: Set<String>,
    onToggleExpanded: (sport: String) -> Unit,
    onClick: (ActivityType) -> Unit,
    expandAll: Boolean = false,
    onCategoryClick: ((SportCategory) -> Unit)? = null,
    categoryTrailing: @Composable RowScope.(SportCategory) -> Unit = {},
    hiddenChoice: (sport: ActivityType) -> ActivityType? = { null },
    openCategories: Set<SportCategory>? = null,
    onToggleCategoryOpen: (SportCategory) -> Unit = {},
    trailing: @Composable (ActivityType) -> Unit,
) {
    val folding = openCategories != null && !expandAll
    // Under a folding category's row, its types line up with its name, past the chevron.
    val indent = if (folding) CATEGORY_CHEVRON_WIDTH else 0.dp
    groups.forEach { (category, types) ->
        if (folding) {
            val open = category in openCategories
            item(key = category.name) { CategoryFoldRow(category, open, { onToggleCategoryOpen(category) }, categoryTrailing) }
            if (!open) return@forEach
        } else {
            stickyHeader(key = category.name) { CategoryHeader(category, onCategoryClick, categoryTrailing) }
        }
        val nested = { type: ActivityType -> type.nestsIn(types) }
        val collapsible = types.filter(nested).mapTo(mutableSetOf()) { it.sport }
        val visible = types.filter { !nested(it) || expandAll || it.sport in expanded }
        items(visible, key = { "${category.name}/${it.sport}/${it.subSport}" }) { type ->
            TypeRow(
                type,
                indent = indent + if (nested(type)) NESTED_INDENT else 0.dp,
                chevron = !expandAll && type.subSport == null && type.sport in collapsible,
                isExpanded = type.sport in expanded,
                hiddenChoice = hiddenChoice,
                onClick = onClick,
                onToggleSport = onToggleExpanded,
                trailing = trailing,
            )
        }
    }
}

/** A type's row: its icon after [indent], its label (over the sub-sport a collapsed sport hides), the [chevron] and [trailing]. */
@Suppress("LongParameterList") // A row's slots and callbacks, passed through from sportTypeList.
@Composable
private fun TypeRow(
    type: ActivityType,
    indent: Dp,
    chevron: Boolean,
    isExpanded: Boolean,
    hiddenChoice: (sport: ActivityType) -> ActivityType?,
    onClick: (ActivityType) -> Unit,
    onToggleSport: (sport: String) -> Unit,
    trailing: @Composable (ActivityType) -> Unit,
) {
    val hidden = if (chevron && !isExpanded) hiddenChoice(type) else null
    Row(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Gutter)
            .clickable { onClick(type) }
            .highlightInset()
            .heightIn(min = TYPE_ROW_MIN_HEIGHT),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActivityTypeIcon(type, Modifier.padding(start = indent))
        Column(Modifier.weight(1f)) {
            Text(activityTypeLabel(type), style = MaterialTheme.typography.bodyLarge)
            hidden?.let {
                Text(activityTypeLabel(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (chevron) ExpandButton(type.sport, isExpanded, onToggle = { onToggleSport(type.sport) })
            trailing(type)
        }
    }
}

/** The expanded sports' tokens for [sportTypeList]: none at first, so a picker opens with every sport collapsed. */
@Composable
fun rememberExpandedSports(): MutableState<Set<String>> =
    rememberSaveable(stateSaver = listSaver(save = { it.toList() }, restore = { it.toSet() })) { mutableStateOf(emptySet()) }

/** The open categories for [sportTypeList]'s folding, seeded once with those [startsOpen] picks. */
@Composable
fun rememberOpenCategories(startsOpen: (SportCategory) -> Boolean): MutableState<Set<SportCategory>> =
    rememberSaveable(
        stateSaver = listSaver(save = { open -> open.map { it.name } }, restore = { names -> names.map(SportCategory::valueOf).toSet() }),
    ) {
        mutableStateOf(SportCategory.entries.filter(startsOpen).toSet())
    }

/** The open categories for [sportTypeList]'s folding, seeded with those of [groups] holding a type [isPicked] picks. */
@Composable
fun rememberOpenCategories(groups: ImmutableList<SportTypeGroup>, isPicked: (ActivityType) -> Boolean): MutableState<Set<SportCategory>> =
    rememberOpenCategories { category ->
        groups.any { it.category == category && it.types.any(isPicked) }
    }

/** The pickers' "Quick" row: a chip per type, selected per [isSelected]. */
@Composable
fun QuickTypeChips(
    types: ImmutableList<ActivityType>,
    isSelected: (ActivityType) -> Boolean,
    onClick: (ActivityType) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlexBox(
        modifier,
        config = {
            wrap(FlexWrap.Wrap)
            gap(8.dp)
        },
    ) {
        types.forEach { type ->
            AppFilterChip(
                selected = isSelected(type),
                onClick = { onClick(type) },
                label = { Text(activityTypeLabel(type)) },
                leadingIcon = { ActivityTypeIcon(type, Modifier.size(AppFilterChipIconSize)) },
            )
        }
    }
}

@Composable
private fun CategoryHeader(
    category: SportCategory,
    onClick: ((SportCategory) -> Unit)?,
    trailing: @Composable RowScope.(SportCategory) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .highlight(placement = HighlightPlacement.Gutter)
            .then(if (onClick != null) Modifier.clickable { onClick(category) }.handCursor() else Modifier)
            .padding(AppHighlight.inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            sportCategoryLabel(category),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        trailing(category)
    }
}

/**
 * A folding category's row: a chevron, turned while open, and its name, the whole row opening or folding it; [trailing] (a mark that
 * selects the category) takes its own clicks.
 */
@Composable
private fun CategoryFoldRow(
    category: SportCategory,
    open: Boolean,
    onToggle: () -> Unit,
    trailing: @Composable RowScope.(SportCategory) -> Unit,
) {
    val stateText = LabelText.expanded(open).string()
    // The hairline leads the row, so it closes the category above with its open types rather than cutting this one from its own.
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth()
                .highlight(placement = HighlightPlacement.Gutter)
                .clickable(onClick = onToggle)
                .handCursor()
                .semantics { stateDescription = stateText }
                .highlightInset()
                .heightIn(min = TYPE_ROW_MIN_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(CATEGORY_CHEVRON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(
                AppIcon.Chevron,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(if (open) EXPANDED_ROTATION else 0f),
            )
            Text(
                sportCategoryLabel(category),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            trailing(category)
        }
    }
}

/** Shows or hides [sport]'s sub-sports. Separate from the row's own click, which selects. */
@Composable
private fun ExpandButton(sport: String, expanded: Boolean, onToggle: () -> Unit) {
    val stateText = LabelText.expanded(expanded).string()
    AppIconButton(
        AppIcon.Chevron,
        contentDescription = stringResource(Res.string.type_picker_toggle_sport, sportLabel(sport)),
        onClick = onToggle,
        modifier = Modifier.rotate(if (expanded) EXPANDED_ROTATION else 0f).semantics { stateDescription = stateText },
    )
}

private const val EXPANDED_ROTATION = 90f

private val CATEGORY_CHEVRON_GAP = 12.dp

/** How far a sub-sport's row sits in from its sport's. */
private val NESTED_INDENT = 24.dp

/** A folding category row's chevron and the gap after it, which its open types are indented by. */
private val CATEGORY_CHEVRON_WIDTH = 24.dp + CATEGORY_CHEVRON_GAP

/** A type row's content height at least: with the inset, Material's 56dp one-line list item. */
private val TYPE_ROW_MIN_HEIGHT = 40.dp
