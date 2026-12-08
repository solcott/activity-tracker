package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.ExpressionWithColumnType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.less

/** [col] from [since] and before [until], each bound only when given: a date window. A filter only, never the audience. */
internal fun <T : Comparable<T>, S : T?> inWindow(col: ExpressionWithColumnType<in S>, since: T?, until: T?): Op<Boolean> =
    (since?.let { col greaterEq it } ?: Op.TRUE) and (until?.let { col less it } ?: Op.TRUE)

/** [col] equals [value] when it's given, else no filter, such as an optional sport. A filter only, never the audience. */
internal fun <T> eqIfGiven(col: ExpressionWithColumnType<T>, value: T?): Op<Boolean> = value?.let { col eq it } ?: Op.TRUE
