package io.github.solcott.activitytracker.data.layout

/**
 * The least width, in dp or points, at which a page lays a side pane beside its content (ui/window-layout): the shared UI's `Expanded`
 * width, and the native pages' wide layout.
 */
const val SIDE_PANE_MIN_WIDTH = 840

/**
 * The least height, in dp or points, a side pane is laid out in, however wide the window: over every phone on its side (about 440 at most)
 * and under the shortest tablet. Settings' split on a native shell asks the same.
 */
const val SIDE_PANE_MIN_HEIGHT = 500
