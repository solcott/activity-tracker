package io.github.solcott.activitytracker.app.interactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth

/**
 * [CommentComposer] as the bar at a page's foot (the Comments screen, a club thread): over a hairline, kept above the keyboard and the
 * navigation bar, in the readable width. [focusRequester] lets the page put the cursor in the field, and [hint] names what it answers.
 */
@Composable
fun CommentComposerBar(
    state: CommentsState,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    hint: String? = null,
) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CommentComposer(state, Modifier.readableWidth(inset = 16.dp).padding(horizontal = 16.dp, vertical = 8.dp), focusRequester, hint)
        }
    }
}
