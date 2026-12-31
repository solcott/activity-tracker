package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/** Runs from the window's top, under the bar that covers [top] of the page, which its place in the page leaves out. */
fun Modifier.underBar(top: Dp): Modifier = layout { measurable, constraints ->
    val under = top.roundToPx()
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - under).coerceAtLeast(0)) { placeable.place(0, -under) }
}
