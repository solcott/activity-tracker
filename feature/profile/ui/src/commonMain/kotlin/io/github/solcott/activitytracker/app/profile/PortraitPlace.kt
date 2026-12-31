package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Where a portrait stands: its [form] and photo's [side], how far its words stand from its sides ([start], [end]), and how much of its top
 * the page's bar covers ([coveredTop]).
 */
@Immutable
internal data class PortraitPlace(
    val form: PortraitForm,
    val side: Dp,
    val start: Dp = 0.dp,
    val end: Dp = 0.dp,
    val coveredTop: Dp = 0.dp,
)
