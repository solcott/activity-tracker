package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.AuthorHeader
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.string

/**
 * The athletes this activity was done together with (feed/group-activities), each opening their activity, and on the owner's page Leave
 * group or Rejoin group, Add people (feed/activity-invites) and, on their copy of another's activity, Leave group. Nothing shows when there
 * are no partners and nothing to offer.
 */
@Composable
internal fun TogetherWith(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val own = state.ownGroup
    if (!state.showsGroup) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.partners.isNotEmpty()) {
            AppSectionHeader(ActivityPageTexts.togetherWith.string())
            // A card of rows like the page's other groups, so its heading lines up with theirs (DESIGN.md "Section headings").
            AppCard {
                Column(Modifier.padding(horizontal = CARD_PADDING, vertical = 8.dp)) {
                    state.partners.forEach { partner ->
                        AuthorHeader(
                            partner.author,
                            Modifier.fillMaxWidth(),
                            onClick = { state.eventSink(ActivityDetailEvent.OpenActivity(partner.uri)) },
                        )
                    }
                }
            }
        }
        if (own != null) {
            if (own.left) Text(ActivityPageTexts.groupLeft.string(), style = MaterialTheme.typography.bodySmall)
            AppTextButton(
                onClick = { state.eventSink(ActivityPageTexts.groupEvent(own)) },
                enabled = !own.busy,
            ) {
                Text(ActivityPageTexts.groupButton(own).string())
            }
            own.error?.let { ErrorText(it) }
        }
        if (state.isOwnCopy) {
            AppTextButton(onClick = { state.eventSink(ActivityDetailEvent.LeaveCopyGroup) }, enabled = !state.leavingCopyGroup) {
                Text(ActivityPageTexts.leaveCopyGroup.string())
            }
            state.copyGroupError?.let { ErrorText(it) }
        }
        if (state.canAddPeople) {
            AppTextButton(onClick = { state.eventSink(ActivityDetailEvent.AddPeople) }) { Text(ActivityPageTexts.addPeople.string()) }
        }
    }
}
