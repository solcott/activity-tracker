package io.github.solcott.activitytracker.lexicon.app

/*
 * The order of [Visibility]'s values, widest first, which the generated object can't hold. This order is privacy logic: a tier admits
 * everyone a narrower one does.
 */

/**
 * [value]'s place in [Visibility.all], 0 the widest. An unknown value ranks as [Visibility.SELF], so it is never shown wider than intended.
 */
fun Visibility.rank(value: String): Int = all.indexOf(value).takeIf { it >= 0 } ?: all.lastIndex

/** Whether [a] is no wider than [b]: as narrow, or narrower. */
fun Visibility.isNoWiderThan(a: String, b: String): Boolean = rank(a) >= rank(b)

/** The narrower of [a] and [b]. */
fun Visibility.narrower(a: String, b: String): String = if (isNoWiderThan(a, b)) a else b

/** The first of [items] whose [visibility] is the narrowest; [items] must not be empty. */
fun <T> Visibility.narrowestBy(items: Iterable<T>, visibility: (T) -> String): T = items.maxBy { rank(visibility(it)) }

/** The first of [items] whose [visibility] is the narrowest, or null when there are none. */
fun <T> Visibility.narrowestByOrNull(items: Iterable<T>, visibility: (T) -> String): T? = items.maxByOrNull { rank(visibility(it)) }

/** [items] widest first by [visibility], keeping the order of those at one tier. */
fun <T> Visibility.widestFirst(items: Iterable<T>, visibility: (T) -> String): List<T> = items.sortedBy { rank(visibility(it)) }

/** [value], narrowed to [cap] if it's wider: a detail category is never more visible than its activity. */
fun Visibility.capped(value: String, cap: String): String = narrower(value, cap)

/** The values no wider than [cap], widest first: what a category picker offers for an activity at [cap]. */
fun Visibility.atMost(cap: String): List<String> = all.drop(rank(cap))

/** [value] if it's a known value, [Visibility.PUBLIC] when it's absent, else [Visibility.SELF]. */
fun Visibility.known(value: String?): String =
    when (value) {
        null -> Visibility.PUBLIC
        in all -> value
        else -> Visibility.SELF
    }
