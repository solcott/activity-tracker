package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.VarCharColumnType

/** This text column's width in characters, read from its table, so a value is cut to the column it goes in rather than to a copy of it. */
internal val Column<out String?>.width: Int
    get() = (columnType as VarCharColumnType).colLength

/** Whether this untrusted text is a DID that fits [column]. */
internal fun String.isDidFor(column: Column<out String?>): Boolean = startsWith("did:") && length <= column.width
