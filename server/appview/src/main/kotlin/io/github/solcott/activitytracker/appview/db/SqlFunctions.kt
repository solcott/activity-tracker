package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.CustomFunction
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.IColumnType
import org.jetbrains.exposed.v1.core.LongColumnType

/**
 * SQL `GREATEST` of [values], as a `BIGINT` (epoch millis, counts): Exposed has no builder for it, and H2 and PostgreSQL both run it. [T]
 * is `Long?` where the result is read as nullable, as an aggregate a `HAVING` keyset compares is.
 */
@Suppress("UNCHECKED_CAST") // T & Any is Long either way.
internal fun <T : Long?> greatest(vararg values: Expression<*>): CustomFunction<T> =
    CustomFunction("GREATEST", LongColumnType() as IColumnType<T & Any>, *values)
