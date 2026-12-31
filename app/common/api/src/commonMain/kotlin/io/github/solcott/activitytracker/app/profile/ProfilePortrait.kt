package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.sidePaneFits
import io.github.solcott.activitytracker.data.layout.SIDE_PANE_MIN_HEIGHT

/**
 * How a profile's portrait heads the page (profile/profile-page), chosen from the window's size and text scale. The Compose and native
 * headers both ask [ProfilePortrait.layout], in dp or points.
 */
enum class PortraitForm {
    /** A phone upright: the photo fills the header from edge to edge, under the status bar and the page's bar. */
    Full,
    /** Between a phone and a side pane, and in a short window: a dusk band with the photo square beside the words. */
    Band,
    /** From a side pane: the photo, square with rounded corners, heads the pane. */
    Pane,
}

/**
 * A portrait's [form] and its photo's [side]: the least height of a [PortraitForm.Full] header (which grows when the words need more room),
 * the square's side in a [PortraitForm.Band], and the widest square of a [PortraitForm.Pane].
 */
class PortraitLayout(val form: PortraitForm, val side: Double)

object ProfilePortrait {
    /** The header's words from its sides and foot, the shade's ease above them, and a framed photo's corners. */
    const val WORDS_INSET = 16
    const val SHADE_EASE = 96
    const val CORNER = 12

    /** The name's size in points, and once it takes more than one line. */
    const val NAME_SIZE = 40
    const val NAME_SIZE_WRAPPED = 32

    /** The letter's size where there's no photo. */
    const val LETTER_SIZE = 420

    private const val FULL_MAX = 400.0
    private const val FULL_OF_HEIGHT = 0.55
    private const val FULL_WIDTH_BELOW = 600.0
    private const val BAND_PHOTO = 160.0
    private const val BAND_PHOTO_SMALL = 96.0
    private const val PANE_PHOTO = 400.0

    /**
     * For a window [width] by [height]. [largeText] shrinks a band's photo, which leaves the words the room they need. A window too short
     * for a side pane (a phone on its side) takes the band with the small photo, however wide.
     */
    fun layout(width: Double, height: Double, largeText: Boolean): PortraitLayout =
        when {
            sidePaneFits(width, height) -> PortraitLayout(PortraitForm.Pane, PANE_PHOTO)
            height < SIDE_PANE_MIN_HEIGHT -> PortraitLayout(PortraitForm.Band, BAND_PHOTO_SMALL)
            width >= FULL_WIDTH_BELOW -> PortraitLayout(PortraitForm.Band, if (largeText) BAND_PHOTO_SMALL else BAND_PHOTO)
            else -> PortraitLayout(PortraitForm.Full, minOf(width, FULL_MAX, height * FULL_OF_HEIGHT))
        }
}
