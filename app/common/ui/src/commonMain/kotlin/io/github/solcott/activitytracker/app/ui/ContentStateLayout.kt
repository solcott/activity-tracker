package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.FooterAtFoot
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_retry
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.isLoading
import org.jetbrains.compose.resources.stringResource

/**
 * Content loaded into [state] (ui/content-loading). Until it first loads: a spinner, or why it failed ([errorKind] says what) with
 * [onRetry]. Once it has: [content], kept through every refresh and failed refresh after. [content] shows those with [RefreshStatus], or a
 * pull to refresh's own spinner.
 */
@Composable
fun <T> ContentStateLayout(
    state: ContentState<T>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable (T) -> Unit,
) {
    // Which of the three to show is ContentShown's rule, shared with the native iOS UI.
    when (val shown = ContentShown.of(state, errorKind)) {
        is ContentShown.Content -> content(state.data)
        is ContentShown.Failure ->
            StateBody(contentPadding, modifier) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ErrorText(shown.error, Modifier.testTag(TestTags.LOAD_ERROR))
                    AppTextButton(onClick = onRetry, Modifier.testTag(TestTags.RETRY)) { Text(stringResource(Res.string.action_retry)) }
                }
            }
        ContentShown.Progress ->
            StateBody(contentPadding, modifier, centered = true) {
                // Off the web the spinner sits exactly where it always has: centred in the page.
                Box(if (showsWebFooter()) Modifier.fillMaxWidth().padding(24.dp) else Modifier, contentAlignment = Alignment.Center) {
                    AppProgressIndicator(Modifier.testTag(TestTags.LOADING))
                }
            }
    }
}

/**
 * A first load's spinner or failure filling the page: [centered] in it or at its top. In the web shell it sits under the sky with the site
 * footer at the window's foot ([FooterAtFoot], ui/web-shell).
 */
// One branch runs at a time, so the body is placed once.
@Suppress("ContentSlotReused")
@Composable
private fun StateBody(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    body: @Composable () -> Unit,
) {
    if (showsWebFooter()) {
        FooterAtFoot(modifier.fillMaxSize(), contentPadding, centered = centered) { body() }
    } else {
        Box(
            modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = if (centered) Alignment.Center else Alignment.TopCenter,
        ) {
            body()
        }
    }
}

/**
 * Over loaded content: a spinner while [state] refreshes (unless [showProgress] is off, for a pull to refresh that shows its own), or why
 * the last refresh failed with [onRetry]. Nothing once it settles.
 */
@Composable
fun RefreshStatus(
    state: ContentState<*>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
) {
    val error = state.errorOrNull
    when {
        error != null -> ErrorRetryRow(UiError(errorKind, error), onRetry, modifier.fillMaxWidth().testTag(TestTags.REFRESH_ERROR))
        state.isLoading && showProgress ->
            Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AppProgressIndicator(Modifier.testTag(TestTags.REFRESHING), small = true)
            }
    }
}
