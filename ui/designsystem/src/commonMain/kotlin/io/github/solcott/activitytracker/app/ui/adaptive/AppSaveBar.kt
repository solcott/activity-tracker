package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Save for an edit of something already saved, beside what changed (DESIGN.md "Save bar"): [title] ("2 changes") over [line] ("Title, Who
 * sees it"; none for a bar with one line), then the filled [saveLabel]. At the bottom of a phone or narrow window it is a bar on the
 * surface with a hairline on top; [inPane] draws it as a card at the top of a wide window's side pane instead. [enabled] is off while
 * nothing has changed or a save runs. The two lines are a live region, so a screen reader hears the count change.
 *
 * A create form takes the same bar to publish (DESIGN.md "Save bar"): what it makes public over its parts ("Publishes the site" over "Ring,
 * centre, name · for anyone to reuse"), or why it can't yet on the [line], and [saveLabel] "Publish"; [busy] shows progress beside it while
 * publishing.
 */
@Composable
fun AppSaveBar(
    title: String,
    line: String?,
    saveLabel: String,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    inPane: Boolean = false,
    busy: Boolean = false,
) {
    val content: @Composable (Modifier) -> Unit = { padding ->
        Row(padding.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                line?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (busy) AppProgressIndicator(Modifier.testTag(AppSaveBarTags.PROGRESS), small = true)
            AppButton(onClick = onSave, modifier = Modifier.testTag(AppSaveBarTags.SAVE), enabled = enabled) { Text(saveLabel) }
        }
    }
    if (inPane) {
        AppCard(modifier.fillMaxWidth().testTag(AppSaveBarTags.BAR)) { Box(Modifier.padding(16.dp)) { content(Modifier) } }
    } else {
        // In the web shell the bar's row stands in the page's column, under the heading, as the form over it does (ui/web-shell).
        val column = if (contentAlignment() is ContentAlignment.Start) Modifier.readableWidth(inset = 16.dp) else Modifier
        Surface(modifier.fillMaxWidth().testTag(AppSaveBarTags.BAR), color = MaterialTheme.colorScheme.surface) {
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                // Above the keyboard while one is up, so Save stays in reach of the field being typed in; over the navigation bar
                // otherwise. What the shell already consumed (a bottom bar's height) isn't counted twice.
                content(
                    Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                        .then(column)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}
