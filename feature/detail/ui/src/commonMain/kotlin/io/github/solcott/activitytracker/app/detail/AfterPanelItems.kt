package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.lazy.LazyListScope

internal const val SOCIAL_KEY = "social"
internal const val TRAINING_LOAD_KEY = "trainingLoad"

/**
 * The items after the logbook panel, in both layouts' first list: the owner's lines about the recording, likes and comments (or where it
 * was shared from), who it was done with, and the training load. [afterPanelKeys] lists their keys.
 */
internal fun LazyListScope.afterPanel(state: ActivityDetailPage, editMembers: (() -> Unit)?) {
    if (ActivityPageTexts.showsManageLines(state)) item(key = MANAGE_KEY) { ManageLines(state, editMembers) }
    item(key = SOCIAL_KEY) { SocialOrShared(state) }
    if (state.showsGroup) item(key = PageJump.GROUP) { TogetherWith(state) }
    item(key = TRAINING_LOAD_KEY) { TrainingLoadCard(state.page.trainingLoad) }
}

/** The keys of [afterPanel]'s items, in order. */
internal fun afterPanelKeys(state: ActivityDetailPage): List<String> = buildList {
    if (ActivityPageTexts.showsManageLines(state)) add(MANAGE_KEY)
    add(SOCIAL_KEY)
    if (state.showsGroup) add(PageJump.GROUP)
    add(TRAINING_LOAD_KEY)
}
