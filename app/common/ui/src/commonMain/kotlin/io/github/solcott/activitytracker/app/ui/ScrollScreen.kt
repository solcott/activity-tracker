package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior

/**
 * A page under a top bar of [title] that marks content scrolled beneath it: the bar's scroll wiring is here so no page can leave it out.
 * [content] is padded by the bars it is given. A list page is a [ListScreen], and a page that is one scrolling column a [ScrollScreen].
 */
@Composable
fun TopBarScreen(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { AppTopBar(title = title, onBack = onBack, scrollBehavior = scrollBehavior) },
        bottomBar = bottomBar,
        content = content,
    )
}

/** A page of text and cards: one readable scrolling column, its items [spacing] apart, under a [TopBarScreen]'s bar. */
@Composable
fun ScrollScreen(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    TopBarScreen(title, onBack, modifier) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}
