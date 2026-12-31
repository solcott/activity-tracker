package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.data.chart.ZoneTone

/**
 * A closed set of zones drawn as a band of colour blocks, one per zone, each with its number and whole range (DESIGN.md "Zone blocks"). The
 * blocks are as wide as each other, lowest first, in as few rows as hold every range on one line; both UIs lay them out by these rules.
 * Lengths are in dp on Compose and points on iOS.
 */
object ZoneBand {
    /** A block's least height; large text makes it taller. */
    const val HEIGHT = 68

    /** Between two blocks, and two rows. */
    const val GAP = 2

    /** Between a block's edge and its text. */
    const val INSET = 6

    /**
     * How many rows [count] blocks take in a band [bandWidth] wide, whose widest text (a range or a number, as measured at the reader's
     * text size) is [textWidth]: as few as leave every block room for it, and at most one block a row.
     */
    fun rowCount(count: Int, bandWidth: Double, textWidth: Double): Int {
        if (count <= 0) return 0
        val needed = textWidth + 2 * INSET
        return (1..count).firstOrNull { rows ->
            val longest = rowSize(count, rows, row = 0)
            (bandWidth - (longest - 1) * GAP) / longest >= needed
        } ?: count
    }

    /** How many of [count] blocks are in row [row] (from 0) of [rows]: as even as they go, the longer rows first (4 over 3, 3 over 2). */
    fun rowSize(count: Int, rows: Int, row: Int): Int = count / rows + if (row < count % rows) 1 else 0

    /** Whether a block's text on [tone] is white rather than ink: only on light's purple, where ink falls short of 4.5:1. */
    fun takesLightInk(tone: ZoneTone, darkTheme: Boolean): Boolean = tone == ZoneTone.Purple && !darkTheme
}
