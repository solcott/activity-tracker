package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed

/** A wide window's side pane (DESIGN.md "Wide windows"): 400dp. */
val SidePaneWidth = 400.dp

/**
 * [content] (a screen's list), with a wide window's [sidePane] [SidePaneWidth] beside it, scrolling on its own and padded by [padding] (a
 * `Scaffold`'s) inside its scroll. With no [sidePane], [content] alone. A screen decides whether it has one (`WindowWidth.Expanded`).
 */
@Composable
fun WithSidePane(
    padding: PaddingValues,
    sidePane: (@Composable ColumnScope.() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Moved, not rebuilt, when the pane comes or goes, so the list keeps its scroll and state across the breakpoint.
    val latest by rememberUpdatedState(content)
    val movable = remember { movableContentOf { latest() } }
    if (sidePane == null) {
        Box(modifier.fillMaxSize()) { movable() }
    } else {
        Row(modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { CompositionLocalProvider(LocalPageBleed provides 0.dp) { movable() } }
            Column(
                Modifier.width(SidePaneWidth).fillMaxHeight().verticalScroll(rememberScrollState()).padding(padding).padding(16.dp),
                content = sidePane,
            )
        }
    }
}
