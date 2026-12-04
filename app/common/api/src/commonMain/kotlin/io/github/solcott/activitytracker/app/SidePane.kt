package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.data.layout.SIDE_PANE_MIN_HEIGHT
import io.github.solcott.activitytracker.data.layout.SIDE_PANE_MIN_WIDTH

/**
 * Whether a page of this size, in points, lays a side pane beside its content (ui/window-layout), as the shared UI does once its window is
 * `Expanded`: [SIDE_PANE_MIN_WIDTH] wide and [SIDE_PANE_MIN_HEIGHT] tall, so a phone on its side shows one column however wide it is. The
 * native pages ask it of the size their root is given.
 */
fun sidePaneFits(width: Double, height: Double): Boolean = width >= SIDE_PANE_MIN_WIDTH && height >= SIDE_PANE_MIN_HEIGHT
