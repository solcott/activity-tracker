package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.or

/** The row's [colA] and [colB] hold [a] and [b] in either order: an unordered pair, such as a block or a pair of athletes. */
internal fun eitherWay(colA: Expression<String>, colB: Expression<String>, a: Expression<String>, b: Expression<String>): Op<Boolean> =
    ((colA eq a) and (colB eq b)) or ((colA eq b) and (colB eq a))

/** [eitherWay] for two given values. */
internal fun eitherWay(colA: Column<String>, colB: Column<String>, a: String, b: String): Op<Boolean> =
    ((colA eq a) and (colB eq b)) or ((colA eq b) and (colB eq a))

/** [rule] holds from [a] to [b] or from [b] to [a], such as a follow either way. */
internal inline fun <T> eitherSide(a: T, b: T, rule: (T, T) -> Op<Boolean>): Op<Boolean> = rule(a, b) or rule(b, a)
