package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.text.TextStyle

/** This style with figures of equal width, so a value that changes, or a column of them, keeps its place. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
