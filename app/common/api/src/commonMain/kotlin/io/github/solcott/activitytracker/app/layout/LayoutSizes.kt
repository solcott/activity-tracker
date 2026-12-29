package io.github.solcott.activitytracker.app.layout

import io.github.solcott.activitytracker.data.layout.PaneSizes

/** Sizes, in dp or points, that the shared UI and the native views lay out by, so the two can't drift apart. */
object LayoutSizes {
    const val PLACE_PANE_WIDTH = PaneSizes.PLACE_PANE_WIDTH

    const val TWO_UP_CARDS_MIN_WIDTH = PaneSizes.TWO_UP_CARDS_MIN_WIDTH

    /** The widest the words of an activity page's header run. */
    const val HEADER_WORDS_MAX_WIDTH = 640

    /** A card's mosaic height (feed/feed-cards), lower than the page's so a card stays a summary. */
    const val CARD_MOSAIC_HEIGHT = 200

    /** The mosaic height on a wide card, so its picture isn't a thin band. */
    const val WIDE_MOSAIC_HEIGHT = 280

    /**
     * The card width from which it takes [WIDE_MOSAIC_HEIGHT]: wider than any phone's card, and narrower than the list a medium window
     * gives it beside its rail.
     */
    const val WIDE_CARD_WIDTH = 480

    /** From this width the Your week card's figures sit beside its bars. */
    const val WEEK_CARD_WIDE_WIDTH = 560

    /** The widest the week over the feed's sky runs. */
    const val SKY_WEEK_MAX_WIDTH = 560
}
