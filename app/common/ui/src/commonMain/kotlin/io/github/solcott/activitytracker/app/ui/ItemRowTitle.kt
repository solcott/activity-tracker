package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A listed thing's title in its item row (DESIGN.md, Person row and Gear item row): [title] in semibold over at most two lines, and the
 * small [badge] beside it (a relationship) or its [status] (Retired), which goes under a long title rather than squeezing it.
 */
@Composable
fun ItemRowTitle(title: String, badge: String?, modifier: Modifier = Modifier, status: StatusMark? = null) {
    // FlowRow, not FlexBox: a FlexBox item never shrinks below its longest word, so a long title would run under the row's trailing
    // control instead of ending in an ellipsis.
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        badge?.let { MarkBadge(it) }
        status?.let { StatusBadge(it) }
    }
}
