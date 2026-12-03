package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.gear_retired
import org.jetbrains.compose.resources.stringResource

/**
 * [row] as every gear list draws it ([GearItemRow]): its thumbnail, name, kind and audience mark, the Retired badge when [showRetired] and
 * it is retired, and its main total trailing when [showTotal] ([GearListTexts.totalParts]).
 */
@Composable
internal fun GearRowItem(
    row: GearRow,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showRetired: Boolean = false,
    showTotal: Boolean = true,
    placement: HighlightPlacement = HighlightPlacement.Fill,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val parts = if (showTotal) GearListTexts.totalParts(row, LocalUnitSystem.current) else null
    GearItemRow(
        name = row.name,
        type = row.type,
        kind = GearListTexts.kind(row).string(),
        onClick = onOpen,
        modifier = modifier,
        photoUrl = row.photoUrl,
        visibility = row.visibility,
        retired = showRetired && row.retired,
        retiredLabel = stringResource(Res.string.gear_retired),
        totalValue = parts?.value?.string(),
        totalUnit = parts?.unit?.string(),
        placement = placement,
        trailing = trailing,
    )
}
