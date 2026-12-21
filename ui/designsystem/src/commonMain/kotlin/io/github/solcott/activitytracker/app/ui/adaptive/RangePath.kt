package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import io.github.solcott.activitytracker.data.layout.SkyRanges

/** A range's outline through [p] (pixels), each peak and valley rounded over [EASE] of the slopes either side, closed along the foot. */
internal fun rangePath(p: List<Offset>, width: Float, height: Float): Path =
    Path().apply {
        moveTo(minOf(0f, p.first().x), height)
        lineTo(minOf(0f, p.first().x), p.first().y)
        lineTo(p.first().x, p.first().y)
        for (i in 1 until p.lastIndex) {
            val (a, b, c) = Triple(p[i - 1], p[i], p[i + 1])
            val start = b + (a - b) * EASE
            val end = b + (c - b) * EASE
            lineTo(start.x, start.y)
            quadraticTo(b.x, b.y, end.x, end.y)
        }
        lineTo(p.last().x, p.last().y)
        lineTo(maxOf(width, p.last().x), p.last().y)
        lineTo(maxOf(width, p.last().x), height)
        close()
    }

/** How much of each slope a peak's or valley's round takes. */
internal const val EASE = SkyRanges.EASE
