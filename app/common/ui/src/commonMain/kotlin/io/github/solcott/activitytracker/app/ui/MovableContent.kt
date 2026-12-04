package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * [content] as one composition that moves, rather than starting again, when a layout places it in another branch, such as a map beside a
 * list on a wide window and above it on a phone: what it remembers (a map's camera, its loaded tiles) stays across the breakpoint. Each
 * call runs the latest [content], so what it captures stays current.
 */
@Composable
fun <P> rememberMovable(content: @Composable (P) -> Unit): @Composable (P) -> Unit {
    val current by rememberUpdatedState(content)
    return remember { movableContentOf { p: P -> current(p) } }
}

/** [rememberMovable] for content taking two parameters. */
@Composable
fun <P1, P2> rememberMovable(content: @Composable (P1, P2) -> Unit): @Composable (P1, P2) -> Unit {
    val current by rememberUpdatedState(content)
    return remember { movableContentOf { p1: P1, p2: P2 -> current(p1, p2) } }
}
