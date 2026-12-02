package io.github.solcott.activitytracker.app.ui.adaptive

/** The four states of [AppGpsStatus], in the order the signal gets better, with Lost apart. */
enum class GpsGlyph {
    /** No fix yet: a dashed target, no bars. */
    Searching,

    /** A fix too old or too rough to trust: muted, one bar. */
    Weak,

    /** A recent, accurate fix: ink, three bars. */
    Good,

    /** The fix is gone: the error colour, slashed. The only state drawn in it (DESIGN.md "The Status Is Ink Rule"). */
    Lost,
}
