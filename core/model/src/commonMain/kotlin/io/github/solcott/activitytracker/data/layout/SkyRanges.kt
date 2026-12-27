package io.github.solcott.activitytracker.data.layout

/**
 * The sky's two ranges (ui/web-shell, ui/phone-sky), shared by the web shell and the phones that draw them and the AppView's link preview
 * cards (feed/link-previews), so they can't drift. Each is a run of points as `x, y` pairs: `x` across [SPAN] (dp in the shell), `y` a
 * fraction of the height from the top.
 */
object SkyRanges {
    /** How wide one run of a range is. */
    const val SPAN: Float = 1440f

    /** How much of each slope a peak's or valley's round takes. */
    const val EASE: Float = 0.16f

    /** The tallest a day's near peak (this week) can be, as a share of the ranges' height. */
    const val NEAR_TOP: Float = 0.82f

    /** The tallest a day's far peak (last week) can be, as a share of the ranges' height. */
    const val FAR_TOP: Float = 0.78f

    /** A day is measured against the busiest day of either week, or an hour when every day is shorter. */
    private const val MIN_SCALE_MINUTES = 60

    /** A day's height as a share of the tallest peak: its [minutes] over the [busiest] day's, never over less than an hour. */
    fun share(minutes: Int, busiest: Int): Float = (minutes / maxOf(MIN_SCALE_MINUTES, busiest).toFloat()).coerceIn(0f, 1f)

    /**
     * Where a day's peak stands, down from the top of ranges [height] tall whose foot is at [ground]: its [share] of the way up to the
     * tallest a peak can be, [top] of the height. The curve's control point: the drawn summit is [summitY].
     */
    fun peakY(share: Float, top: Float, height: Float, ground: Float): Float = ground - share * (ground - (1 - top) * height)

    /** Where the drawn summit of a day's peak is: the round between its two slopes passes [EASE] / 2 of the way down from [peakY]. */
    fun summitY(share: Float, top: Float, height: Float, ground: Float): Float {
        val peak = peakY(share, top, height, ground)
        return peak + (ground - peak) * EASE / 2
    }

    /**
     * The far range's colour under the light sky (ARGB); the sky itself is [ShellPalette.Light]'s `selected`, the near range its
     * `nearRange`.
     */
    const val FAR_LIGHT: Long = 0xFF7C63DC

    /** The far range: broad, darker, behind. */
    val FAR: List<Float> =
        listOf(
            0f,
            .40f,
            120f,
            .30f,
            260f,
            .37f,
            380f,
            .18f,
            470f,
            .33f,
            600f,
            .19f,
            720f,
            .36f,
            820f,
            .23f,
            980f,
            .36f,
            1080f,
            .12f,
            1200f,
            .30f,
            1320f,
            .19f,
            1440f,
            .33f,
        )

    /** The near range: sharper, lighter, meeting the page. */
    val NEAR: List<Float> =
        listOf(
            0f,
            .89f,
            180f,
            .87f,
            300f,
            .78f,
            440f,
            .85f,
            500f,
            .64f,
            560f,
            .82f,
            640f,
            .51f,
            700f,
            .70f,
            780f,
            .89f,
            840f,
            .77f,
            890f,
            .56f,
            940f,
            .33f,
            1000f,
            .86f,
            1060f,
            .73f,
            1120f,
            .38f,
            1180f,
            .80f,
            1230f,
            .60f,
            1300f,
            .86f,
            1440f,
            .89f,
        )
}
