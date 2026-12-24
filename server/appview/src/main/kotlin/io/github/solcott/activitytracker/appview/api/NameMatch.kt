package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.likeStartsWith
import io.github.solcott.activitytracker.appview.db.likeWildcards
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.ExpressionWithColumnType
import org.jetbrains.exposed.v1.core.LikePattern
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.concat
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringLiteral

/**
 * The LIKE patterns a name search ranks by, for an already lower-cased query [q], its LIKE metacharacters escaped: names starting with it,
 * names with a word starting with it, and names holding it anywhere. Athlete search and segment name search share them.
 */
internal class NameMatch(q: String) {
    val prefix: LikePattern = likeStartsWith(q)
    val wordPrefix: LikePattern = likeWildcards("% ") + prefix
    val anywhere: LikePattern = likeWildcards("%") + prefix
}

/** The shortest query a trigram index can narrow a match anywhere in a name by. */
private const val TRIGRAM_LENGTH = 3

/** A name's text as no trigram index matches it: joined with nothing. */
private fun unindexed(name: ExpressionWithColumnType<String>): ExpressionWithColumnType<String> = concat(name, stringLiteral(""))

/**
 * Whether a lower-cased [name] holds [q] anywhere, for a search that ranks all its matches in one statement. Under three characters its
 * trigram index can't narrow them, and PostgreSQL, not knowing that, reads the whole index and then the whole table, so the name is matched
 * as the index can't.
 */
internal fun nameHolds(name: ExpressionWithColumnType<String>, q: String, match: NameMatch): Op<Boolean> =
    (if (q.length < TRIGRAM_LENGTH) unindexed(name) else name) like match.anywhere

/**
 * The conditions a ranked name search on a lower-cased [name] reads its matches under, every match of one ranking before all of the next
 * ([RankedRows]): one, anywhere in the name, for a [q] the name's trigram index narrows by. A shorter one it can't, and PostgreSQL, not
 * knowing that, reads the whole index and then the whole table. So names with a word starting with it (which the index does narrow by, a
 * word's start having trigrams of its own) come first, and the mid-word matches only once those run out. Those match the name joined with
 * nothing, which no index matches, so PostgreSQL scans the table once, or drives from a box's cells. Their exclusion of word starts is over
 * the same joined name: PostgreSQL tries the cheaper condition first, and over the plain name that is the exclusion, run on every row.
 */
internal fun nameTiers(name: ExpressionWithColumnType<String>, q: String, match: NameMatch): List<Op<Boolean>> {
    if (q.length >= TRIGRAM_LENGTH) return listOf(name like match.anywhere)
    val wordStart = (name like match.prefix) or (name like match.wordPrefix)
    val joined = unindexed(name)
    val midWord = not((joined like match.prefix) or (joined like match.wordPrefix))
    return listOf(wordStart, (joined like match.anywhere) and midWord)
}

/**
 * The rows of [tiers] as one ranked run: [read] gives `size` rows of one tier from `skip`, and every tier's rows rank before the next's. A
 * later tier is read only once the ones before it run out. Calls of [RankedRows.read] follow on, each skipping what the ones before gave. A
 * caller whose first skips rows, as a page read by offset does, also gives [count], a tier's size: a tier skipped right past gives no row
 * to say where it ends.
 */
internal class RankedRows<T>(
    private val tiers: List<Op<Boolean>>,
    private val count: ((where: Op<Boolean>) -> Long)? = null,
    private val read: (where: Op<Boolean>, size: Int, skip: Long) -> List<T>,
) {
    private var tier = 0
    private var earlier = 0L

    fun read(size: Int, skip: Long): List<T> {
        val rows = mutableListOf<T>()
        while (rows.size < size && tier < tiers.size) {
            val asked = size - rows.size
            val from = skip + rows.size - earlier
            val got = read(tiers[tier], asked, from)
            rows += got
            if (got.size < asked) {
                val skippedPast = got.isEmpty() && from > 0 && tier < tiers.lastIndex
                earlier = if (skippedPast && count != null) earlier + count(tiers[tier]) else skip + rows.size
                tier++
            }
        }
        return rows
    }
}

/** How well a name matches a name search: the whole name, its start, a word's start, anywhere. Lower is better. */
internal const val NAME_WHOLE = 0
internal const val NAME_PREFIX = 1
internal const val NAME_WORD = 2
internal const val NAME_ANYWHERE = 3

/**
 * How well a lower-cased [name] matches [q] in SQL, as [rankOf] ranks it in Kotlin ([NAME_WHOLE] best). Segment and dive site name searches
 * order by it.
 */
internal fun nameRank(name: ExpressionWithColumnType<String>, q: String, match: NameMatch): Expression<Int> =
    Case()
        .When(name eq q, intLiteral(NAME_WHOLE))
        .When(name like match.prefix, intLiteral(NAME_PREFIX))
        .When(name like match.wordPrefix, intLiteral(NAME_WORD))
        .Else(intLiteral(NAME_ANYWHERE))
