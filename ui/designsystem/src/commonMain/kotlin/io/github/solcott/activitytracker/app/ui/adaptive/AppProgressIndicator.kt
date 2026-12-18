package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.progress_loading
import org.jetbrains.compose.resources.stringResource

/**
 * An indeterminate spinner: Material's ring, which a screen reader names Loading. [small] is for a button: it shrinks the ring and names
 * nothing, since the button's own label says what is under way.
 */
@Composable
fun AppProgressIndicator(modifier: Modifier = Modifier, small: Boolean = false) {
    if (small) {
        CircularProgressIndicator(modifier = modifier.size(16.dp), strokeWidth = 2.dp)
    } else {
        val label = stringResource(Res.string.progress_loading)
        CircularProgressIndicator(modifier = modifier.semantics { contentDescription = label }, strokeWidth = 4.dp)
    }
}
