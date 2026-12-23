package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.data.layout.SIDE_PANE_MIN_HEIGHT
import io.github.solcott.activitytracker.data.layout.SIDE_PANE_MIN_WIDTH

/**
 * Whether a page of this size, in points, lays a side pane beside its content (ui/window-layout), as the shared UI does once its window is
 * `Expanded`: [SIDE_PANE_MIN_WIDTH] wide and [SIDE_PANE_MIN_HEIGHT] tall, so a phone on its side shows one column however wide it is. The
 * native pages ask it of the size their root is given.
 */
fun sidePaneFits(width: Double, height: Double): Boolean = width >= SIDE_PANE_MIN_WIDTH && height >= SIDE_PANE_MIN_HEIGHT

/**
 * Whether a full-window map of this size puts its list at the side rather than in a sheet (places/explore): a window too short for a sheet
 * to leave the map more than a strip, and wide enough for both, which is every phone on its side.
 */
fun sideListFits(width: Double, height: Double): Boolean = width >= SIDE_LIST_MIN_WIDTH && height < SIDE_PANE_MIN_HEIGHT

/** How wide that list is: 360, or half of a narrower window. */
fun sideListWidth(width: Double): Double = minOf(SIDE_LIST_WIDTH, width / 2)

private const val SIDE_LIST_MIN_WIDTH = 600.0
private const val SIDE_LIST_WIDTH = 360.0
