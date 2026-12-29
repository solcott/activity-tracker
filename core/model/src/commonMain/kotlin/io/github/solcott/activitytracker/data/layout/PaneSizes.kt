package io.github.solcott.activitytracker.data.layout

/**
 * Widths, in dp or points, that the design system and the iOS app both lay pages out by. They're here, under the design system, which sees
 * no contracts; the native views read them through `LayoutSizes` (`:app-common-api`).
 */
object PaneSizes {
    /** A place page's pane beside its map. */
    const val PLACE_PANE_WIDTH = 380

    /** From this width a page's cards beside the side pane sit two up. */
    const val TWO_UP_CARDS_MIN_WIDTH = 640
}
