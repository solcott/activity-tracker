package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import kotlinx.collections.immutable.ImmutableList

/** A pool swim's lengths ([StructureTableTexts.lengths]). */
@Composable
internal fun LengthTable(lengths: ImmutableList<LengthRow>, maxRows: Int = Int.MAX_VALUE) =
    DetailTableRows(StructureTableTexts.lengths(lengths), ROW_NUMBER_WIDTH, maxRows)

/** A workout's sets ([StructureTableTexts.sets]). */
@Composable
internal fun SetTable(sets: ImmutableList<SetRow>, maxRows: Int = Int.MAX_VALUE) =
    DetailTableRows(StructureTableTexts.sets(sets, LocalUnitSystem.current), ROW_NUMBER_WIDTH, maxRows)

/** A multisport activity's legs ([StructureTableTexts.legs]), the sport's name given a wider first column. */
@Composable
internal fun LegTable(legs: ImmutableList<LegRow>, maxRows: Int = Int.MAX_VALUE) =
    DetailTableRows(StructureTableTexts.legs(legs, LocalUnitSystem.current), ROW_NAME_WIDTH, maxRows)

/** A token as words: "single_arm_cable_row" is "Single arm cable row", "warmUp" is "Warm up". */
internal fun readableToken(token: String): String = LapTableTexts.readableToken(token)

private val ROW_NUMBER_WIDTH = 56.dp
