package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.lexicon.AtUri
import org.jetbrains.exposed.v1.core.Column

/** What [refreshBoardEfforts] rebuilds: one activity's or one athlete's rows, or every row. */
internal sealed interface BoardScope {
    /** A scope of the rows whose [rows] column, and the efforts whose [efforts] column, is [value]: all of them [author]'s. */
    sealed interface Keyed : BoardScope {
        val author: String
        val rows: Column<String>
        val efforts: Column<String>
        val value: String
    }

    data class Activity(val uri: String) : Keyed {
        override val author: String
            get() = AtUri(uri).authority

        override val rows
            get() = SegmentBoardEfforts.activityUri

        override val efforts
            get() = SegmentEfforts.activityUri

        override val value
            get() = uri
    }

    data class Author(val did: String) : Keyed {
        override val author
            get() = did

        override val rows
            get() = SegmentBoardEfforts.authorDid

        override val efforts
            get() = SegmentEfforts.authorDid

        override val value
            get() = did
    }

    data object Everything : BoardScope
}
