package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.preview.AppPreview

/**
 * Drags a place page's sheet up to full height (ui/card-pages), as a reader does before its list scrolls: at the middle height the list's
 * lower part lies below the window, so a row scrolled there can't be tapped.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.expandSheet() {
    onNode(hasScrollToNodeAction()).performTouchInput { swipeUp() }
    waitForIdle()
}

/**
 * [content] in [AppPreview] on a page taller than any list it holds, so every card is laid out at once and their order can be read from
 * where they sit, with nothing scrolled between reads.
 */
@Composable
internal fun TallPage(content: @Composable () -> Unit) {
    Box(Modifier.requiredSize(TALL_WIDTH, TALL_HEIGHT)) { AppPreview { content() } }
}

private val TALL_WIDTH = 400.dp
private val TALL_HEIGHT = 6000.dp
