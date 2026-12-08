package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.appview.index.Placement
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder

/**
 * A table whose rows are served by tier, like an activity's: each row's [visibility] is the tier space it's stored in or copied at, its
 * [authorDid] is the athlete whose relationships admit viewers, and [servedRecord] (with [servedCid] when the row is that record itself) is
 * what a takedown hides. Queries judge such rows with `visibleTo` in one call over these columns, so author and record can't be swapped.
 */
interface TierRow {
    val visibility: Column<String>
    val authorDid: Column<String>
    val servedRecord: Column<String>
    val servedCid: Column<String>?
        get() = null
}

/** A [TierRow] that belongs to an activity, whose takedown hides it: its [activityUri] is the [servedRecord]. */
interface ActivityTierRow : TierRow {
    val activityUri: Column<String>
    override val servedRecord: Column<String>
        get() = activityUri
}

/** A table whose rows are placed by where their record is stored: the [origin] it came from and the [visibility] that origin stands for. */
interface PlacedRow {
    val authorDid: Column<String>
    val visibility: Column<String>
    val origin: Column<String>
}

/**
 * Places the row of [author]'s record by [placement], where it's stored: the tier comes from its origin, and the record's own `visibility`
 * field, if any, is ignored.
 */
internal fun UpdateBuilder<*>.placeTierRow(table: PlacedRow, author: Did, placement: Placement) {
    this[table.authorDid] = author.value
    this[table.visibility] = placement.visibility
    this[table.origin] = placement.origin
}

/** [placeTierRow] for a row that belongs to [activity]. */
internal fun <T> UpdateBuilder<*>.placeTierRow(table: T, author: Did, activity: AtUri, placement: Placement)
    where T : PlacedRow, T : ActivityTierRow {
    placeTierRow(table, author, placement)
    this[table.activityUri] = activity.value
}
