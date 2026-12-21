package io.github.solcott.activitytracker.app.icon

import io.github.solcott.activitytracker.lexicon.app.ActivityType

/**
 * [SportIconNames] for the iOS app. The names live in `:core-model`, which the AppView's link previews read too, and Swift export reaches
 * `:core-model` only as far as a contract's signatures name its types, so the native UI asks here.
 */
object SportImages {
    /** Every image a sport can draw ([SportIconNames.all]), for the test that each is in the asset catalog. */
    val all: Set<String>
        get() = SportIconNames.all

    /** The image for [type]: its sub-sport's, else its sport's, else the generic one ([SportIconNames.of]). */
    fun of(type: ActivityType): String = SportIconNames.of(type)
}
