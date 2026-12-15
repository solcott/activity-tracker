package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.appview.index.Placement
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere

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
 * An activity's rows listed by a record: the activity record ([RECORD]), whose one copy replaces every origin's, or a details record
 * ([DETAILS]) at each [origin]. [listedIn] says which, so one record's rows are replaced or dropped without touching the other's.
 */
interface ListedTierRow : ActivityTierRow, PlacedRow {
    val listedIn: Column<String>

    companion object {
        const val RECORD = "record"
        const val DETAILS = "details"
    }
}

/**
 * Drops the rows of [table] that [activity]'s [listing] record listed: at [origin] only, or at every origin when [origin] is null (the
 * activity record has one copy indexed, so its rows replace every origin's).
 */
internal fun <T> JdbcTransaction.dropListing(table: T, activity: AtUri, listing: String, origin: String?)
    where T : Table, T : ListedTierRow {
    table.deleteWhere {
        (activityUri eq activity.value) and (listedIn eq listing) and (if (origin == null) Op.TRUE else this.origin eq origin)
    }
}

/** What [dropListing] drops before a replace: [listing]'s rows at [placement]'s origin, or at every origin for the activity record. */
internal fun <T> JdbcTransaction.dropReplacedListing(table: T, activity: AtUri, placement: Placement, listing: String)
    where T : Table, T : ListedTierRow = dropListing(table, activity, listing, placement.origin.takeIf { listing != ListedTierRow.RECORD })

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
