package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether a screen may move focus to a text field on its own (opening to type, choosing a comment to reply to), which opens the keyboard.
 * On everywhere but `:androidApp`'s screenshot tests, whose `ScreenPreview` turns it off through `AppPreview`'s `autoFocus`: layoutlib
 * can't show a keyboard and now and then crashes trying to (`LatencyTracker`'s initialiser). UI tests keep it on, so they still see focus
 * taken.
 */
val LocalAutoFocus = staticCompositionLocalOf { true }
