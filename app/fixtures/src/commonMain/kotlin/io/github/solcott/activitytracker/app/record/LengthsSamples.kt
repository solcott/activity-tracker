package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.data.activity.LengthMiscount
import io.github.solcott.activitytracker.lexicon.app.SwimStroke
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The Lengths strip and its sheet (feed/length-editor). */
object LengthsSamples {
    private fun pool(count: Int) = PoolField(PoolKind.Meters25, pool = PoolSize.of(centimeters = 2_500), count = count)

    private val missedTurn = LengthCheck(index = 13, number = 14, LengthMiscount.Fix.SplitIn2, seconds = 62)
    private val extraTurn = LengthCheck(40, 40, LengthMiscount.Fix.Join, seconds = 14, nextSeconds = 17)

    /** 62 lengths, one with a missed turn and two that are one. */
    val toCheck: LengthsField
        get() = LengthsField(pool(62), persistentListOf(missedTurn, extraTurn))

    /** Nothing looks wrong. */
    val good: LengthsField
        get() = LengthsField(pool(62))

    /** More miscounts than the strip lists, one of two missed turns. */
    val many: LengthsField
        get() =
            LengthsField(
                pool(62),
                persistentListOf(
                    missedTurn,
                    LengthCheck(20, 21, LengthMiscount.Fix.SplitIn3, seconds = 94),
                    extraTurn,
                    LengthCheck(50, 49, LengthMiscount.Fix.SplitIn2, seconds = 61),
                    LengthCheck(55, 54, LengthMiscount.Fix.SplitIn2, seconds = 63),
                ),
            )

    /** Corrected from 60 lengths of 25 m to 62. */
    val corrected: LengthsField
        get() = LengthsField(pool(62), recorded = pool(60))

    /** Another pool, with a length no pool has. */
    val wrongPool: LengthsField
        get() =
            LengthsField(
                PoolField(
                    PoolKind.Other,
                    other = EntryFigureField(textFieldStateOf("400"), PoolTexts.wrongOther(inYards = false)),
                    count = 62,
                ),
                recorded = pool(62),
            )

    val unreadable: LengthsField
        get() = LengthsField(unreadable = true)

    private val strokes =
        listOf(
                SwimStroke.FREESTYLE,
                SwimStroke.BACKSTROKE,
                SwimStroke.BREASTSTROKE,
                SwimStroke.BUTTERFLY,
                SwimStroke.IM,
                SwimStroke.MIXED,
                SwimStroke.DRILL,
            )
            .map { StrokeChoice(it, selected = it == SwimStroke.FREESTYLE) }
            .toImmutableList()

    /** A swim's lengths: the 14th with a missed turn, a rest after the 15th, a breaststroke, some drills, and one removed. */
    private val lines =
        (List(REST_AT) { i ->
                val missed = i == missedTurn.index
                LengthLine(
                    i,
                    i + 1,
                    seconds = if (missed) 62 else 30 + i % 2,
                    stroke = if (i == REST_AT - 1) SwimStroke.BREASTSTROKE else SwimStroke.FREESTYLE,
                    strokes = if (missed) 37 else 18,
                    hint = LengthMiscount.Fix.SplitIn2.takeIf { missed },
                    maxParts = 4,
                    canJoin = i < REST_AT - 1,
                    canRemove = true,
                )
            } +
                LengthLine(REST_AT, null, seconds = 45) +
                List(4) { i ->
                    val stroke = if (i == 0) SwimStroke.DRILL else SwimStroke.FREESTYLE
                    LengthLine(REST_AT + 1 + i, REST_AT + 1 + i, 38 - i, stroke, 14 + i, maxParts = 4, canJoin = i < 3, canRemove = true)
                } +
                LengthLine(REST_AT + 5, null, seconds = 41, removed = true))
            .toImmutableList()

    /** The list from the 12th length on, as scrolled there, so its pictures show what it can. */
    private val shown = lines.drop(11).toImmutableList()

    private fun sheet(lines: List<LengthLine>) = LengthsSheet(lines.toImmutableList(), pool(lines.count { it.number != null }))

    /** Every length, none opened. */
    val sheet: LengthsSheet
        get() = sheet(lines)

    /** The length with a missed turn, opened. */
    val sheetOpened: LengthsSheet
        get() = sheet(shown.map { it.copy(opened = it.number == missedTurn.number) }).copy(strokes = strokes)

    /** A removed length opened, to put it back. */
    val sheetRemoved: LengthsSheet
        get() = sheet(shown.map { it.copy(opened = it.removed) })

    /** Three lengths selected, of two strokes. */
    val sheetSelecting: LengthsSheet
        get() =
            sheet(shown.map { it.copy(selected = it.number in 15..17) })
                .copy(selecting = true, strokes = strokes.map { it.copy(selected = false) }.toImmutableList())

    /** Selecting, with none selected yet. */
    val sheetSelectingNone: LengthsSheet
        get() = sheet(shown).copy(selecting = true)

    /** A long swim's 400 lengths. */
    val sheetLong: LengthsSheet
        get() =
            sheet(List(400) { LengthLine(it, it + 1, 30, SwimStroke.FREESTYLE, 18, maxParts = 4, canJoin = it < 399, canRemove = true) })

    private const val REST_AT = 15
}
