package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.uistate.PagedState

/**
 * An organization's members tab (clubs/delegated-verification): the organizations it verifies, each a row with its avatar, name and
 * "@handle · Team" opening its page ([onOpen], with whether it is a club), paged as every list is, under a heading per relation when
 * they're mixed. iOS draws the same as `VouchedOrganizationRows`.
 */
fun LazyListScope.vouchedOrganizations(
    state: PagedState<VouchedOrganization, Unit>,
    onOpen: (did: String, isClub: Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    pagedRefreshStatus(state, UiError.Kind.LoadVouched, onRetry)
    itemsIndexed(state.items, key = { _, member -> "vouched:${member.organization.did.value}" }) { index, member ->
        val org = member.organization
        // A mixed tab lists each relation under its heading (Teams, then Chapters), as getVouched orders them, its rows on the page.
        val heading = VouchTexts.memberHeading(state.items, index)
        Column {
            heading?.let { AppGroupHeader(it.string(), top = if (index == 0) 8.dp else PageRhythm.SectionGap, inset = 0.dp) }
            val name = LabelText.name(VouchTexts.memberName(org)).string()
            AppGroup(top = 0.dp, inset = 0.dp) {
                if (index > 0 && heading == null) AppStripDivider()
                AppItemRow(
                    title = { Text(name, style = MaterialTheme.typography.bodyLarge) },
                    onClick = { onOpen(org.did.value, member.isClub) },
                    leading = { ClubAvatar(org.did.value, name, org.avatar, 40.dp) },
                ) {
                    Text(
                        VouchTexts.memberLine(org).string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    pagedFooter(state, UiError.Kind.LoadVouched, onRetry) {
        Text(
            VouchTexts.membersEmpty.string(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
