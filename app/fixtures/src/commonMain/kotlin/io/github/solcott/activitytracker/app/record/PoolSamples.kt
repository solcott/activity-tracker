package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.textfield.textFieldStateOf

/** The Pool strip (record/manual-entry). */
object PoolSamples {
    private fun figure(text: String) = EntryFigureField(textFieldStateOf(text))

    /** Nothing typed and nothing to start from: the strip reads None. */
    val none: PoolField
        get() = PoolField()

    /** 64 lengths of a 25 yd pool. */
    val yards: PoolField
        get() = PoolField(PoolKind.Yards25, lengths = figure("64"), pool = PoolSize.of(2_286), count = 64)

    /** The same, in a form in miles. */
    val imperial: PoolField
        get() = yards.copy(units = UnitSystem.Imperial)

    val meters: PoolField
        get() = PoolField(PoolKind.Meters25, lengths = figure("40"), pool = PoolSize.of(2_500), count = 40)

    /** A 50 m pool and no lengths. */
    val alone: PoolField
        get() = PoolField(PoolKind.Meters50, pool = PoolSize.of(5_000), canClear = true)

    /** A hotel's 12.5 m pool. */
    val other: PoolField
        get() = PoolField(PoolKind.Other, other = figure("12.5"), lengths = figure("30"), pool = PoolSize.of(1_250), count = 30)

    /** Starting from the last swim at the venue, nothing used yet. */
    val suggested: PoolField
        get() = PoolField(PoolKind.Yards25, suggested = PoolSuggestion(2_286, PoolSource.LastSwimThere, "Kearns Aquatic Center"))

    /** Lengths with no pool to count them in. */
    val noPool: PoolField
        get() = PoolField(lengths = figure("40"), count = 40, needsPool = true)

    /** Both past their limits. */
    val wrong: PoolField
        get() =
            PoolField(
                PoolKind.Other,
                other = EntryFigureField(textFieldStateOf("400"), PoolTexts.wrongOther(inYards = true)),
                otherInYards = true,
                lengths = EntryFigureField(textFieldStateOf("99999"), PoolTexts.wrongLengths),
            )
}
