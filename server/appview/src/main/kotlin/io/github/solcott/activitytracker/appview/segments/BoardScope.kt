package io.github.solcott.activitytracker.appview.segments

/** What [refreshBoardEfforts] rebuilds: one activity's, one athlete's or one segment's rows, or every row. */
internal sealed interface BoardScope {
    data class Activity(val uri: String) : BoardScope

    data class Author(val did: String) : BoardScope

    data class Segment(val uri: String) : BoardScope

    data object Everything : BoardScope
}
