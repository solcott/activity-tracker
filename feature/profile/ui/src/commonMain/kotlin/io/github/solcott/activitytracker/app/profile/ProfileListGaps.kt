package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.underTabs

/** Whether the shown list has the tabs over it. */
internal val ProfileState.underTabs: Boolean
    get() = showsActivities && showsTabRow

/** Over what opens the shown list, so that it is seen [PageRhythm.UnderTabs] under the tabs, for one with [own] space over it already. */
internal fun ProfileState.topOf(own: Dp): Dp = if (underTabs) PageRhythm.UnderTabs - own else 0.dp

/** [topOf] a post, whose author's avatar is in a touch target. */
@Composable
@ReadOnlyComposable
internal fun postTop(state: ProfileState): Dp = if (state.underTabs) (underTabs(POST_AVATAR) - CARD_SPACE).coerceAtLeast(0.dp) else 0.dp

/** Takes [by] off its height, so the list's spacing after it is gone and what follows sets its own gap under the tabs. */
internal fun Modifier.closeUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - by.roundToPx()).coerceAtLeast(0)) { placeable.place(0, 0) }
}

/** Between the lists' items. */
internal val LIST_SPACING = 12.dp

/** The space an activity or post has over it, and how tall a post's avatar is drawn. */
internal val CARD_SPACE = 4.dp
private val POST_AVATAR = 32.dp
