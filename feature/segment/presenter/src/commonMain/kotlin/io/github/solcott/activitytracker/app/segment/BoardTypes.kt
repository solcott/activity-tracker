package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.boards.BoardTypes
import io.github.solcott.activitytracker.app.boards.rememberBoardTypes
import io.github.solcott.activitytracker.data.segments.BoardMeta
import kotlinx.collections.immutable.toImmutableList

/** [rememberBoardTypes] for a segment board's page, whose meta is [meta]. */
@Composable
internal fun rememberBoardTypes(meta: BoardMeta<*>?, requested: String?): BoardTypes =
    rememberBoardTypes(meta?.let { BoardTypes(it.board, it.boards.toImmutableList()) }, requested)
