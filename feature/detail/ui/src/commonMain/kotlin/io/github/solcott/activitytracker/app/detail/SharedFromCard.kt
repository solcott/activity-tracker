package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.string

/**
 * Another app's shared activity in place of the social card (feed/formy-activities): the app it came from, and a link to its page there
 * when the app gave one. It has no likes or comments here. On the owner's own, it says the copy is read-only here and leads with Bring into
 * the app, the link then a text action under it (feed/formy-adoption).
 */
@Composable
internal fun SharedFrom(state: ActivityDetailPage, onBringIn: () -> Unit, modifier: Modifier = Modifier) {
    val uris = LocalUriHandler.current
    AppGroup(modifier, inset = 0.dp, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        state.sharedFrom?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
        if (state.canBringIn) {
            Text(ActivityPageTexts.bringInExplained.string(), style = MaterialTheme.typography.bodySmall)
            AppButton(onClick = onBringIn) {
                Text(ActivityPageTexts.bringIn.string())
            }
        }
        val link = state.sharedLink
        val label = state.openShared
        if (link != null && label != null)
            AppTextButton(onClick = { uris.openUri(link) }, Modifier.offset(x = -AppHighlight.Horizontal)) { Text(label.string()) }
    }
}
