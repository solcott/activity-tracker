package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.activity.DiveCorrections
import io.github.solcott.activitytracker.data.activity.isEdited
import io.github.solcott.activitytracker.data.activity.isTyped
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** What a figure added by hand is called: [first] in the sentence, with a capital, and [next] further on. */
internal class AddedName(val first: AppText, val next: AppText)

/** What a recorded dive's page says its athlete [edited], a sentence each, and [added] by hand (feed/dive-editor). */
internal class RecordedDiveTexts private constructor(val edited: ImmutableList<AppText>, val added: ImmutableList<AddedName>) {
    @Suppress("TooManyFunctions") // One per figure of the dive.
    companion object {
        /** Of [dive] as served to the viewer; nothing for one as its computer recorded it, and for one typed in whole. */
        fun of(dive: ActivityDive?): RecordedDiveTexts =
            if (dive?.isEdited != true) RecordedDiveTexts(persistentListOf(), persistentListOf())
            else RecordedDiveTexts(edited(dive).toImmutableList(), (figures(dive) + tanks(dive)).toImmutableList())

        private fun edited(dive: ActivityDive): List<AppText> {
            val rmv = AppText.named("typed_dive_rmv").takeIf { dive.rmv != null && dive.isTyped(TypedDiveFigure.RMV) }
            return listOfNotNull(number(dive), visibility(dive)) + sizes(dive) + gases(dive) + listOfNotNull(rmv)
        }

        // Some computers write a number or a visibility they don't have as 0: one typed over that is added.
        private fun ActivityDive.replacedNumber(): Int? = recorded?.diveNumber?.takeIf { it > 0 && isTyped(TypedDiveFigure.DIVE_NUMBER) }

        private fun ActivityDive.replacedVisibility(): Long? =
            recorded?.visibility?.takeIf { it > 0 && isTyped(TypedDiveFigure.VISIBILITY) }

        private fun ActivityDiveTank.replacedSize(): Long? = recorded?.volume?.takeIf { it > 0 && isTyped(TypedTankFigure.VOLUME) }

        private fun number(dive: ActivityDive): AppText? =
            dive.replacedNumber()?.let { AppText.named("typed_dive_number_recorded", AppText.written(it.toString())) }

        private fun visibility(dive: ActivityDive): AppText? = dive.replacedVisibility()?.let { AppText.named("typed_dive_visibility") }

        private fun sizes(dive: ActivityDive): List<AppText> =
            dive.tanks.orEmpty().mapIndexedNotNull { index, tank ->
                tank.replacedSize()?.let { AppText.named("typed_dive_size", numbered(index)) }
            }

        /** What the computer was set to, and that its deco and oxygen figures, when it has some, are for that. */
        private fun gases(dive: ActivityDive): List<AppText> {
            val was = DiveCorrections.correctedGases(dive).map { DiveText.gasName(it.from.oxygen, it.from.helium) }.distinct()
            val names = AppText.prose(was) ?: return emptyList()
            return listOfNotNull(
                AppText.named(if (was.size == 1) "typed_dive_gas" else "typed_dive_gases", names),
                AppText.named("typed_dive_deco", names).takeIf { dive.hasDecoFigures() },
            )
        }

        private fun ActivityDive.hasDecoFigures(): Boolean =
            listOf(startCns, endCns, otu, startN2, endN2, noFlyTime, desaturationTime, highestPpO2).any { it != null }

        private fun figures(dive: ActivityDive): List<AddedName> =
            listOfNotNull(
                AddedName(AppText.named("typed_first_dive_number"), AppText.named("dive_name_number")).takeIf {
                    dive.isTyped(TypedDiveFigure.DIVE_NUMBER) && dive.replacedNumber() == null
                },
                AddedName(AppText.named("typed_first_visibility"), AppText.named("dive_name_visibility")).takeIf {
                    dive.isTyped(TypedDiveFigure.VISIBILITY) && dive.replacedVisibility() == null
                },
                AddedName(AppText.named("typed_first_water_temp"), AppText.named("dive_name_water_temp")).takeIf {
                    dive.isTyped(TypedDiveFigure.MIN_TEMPERATURE)
                },
                AddedName(AppText.named("typed_first_water"), AppText.named("dive_name_water")).takeIf {
                    dive.isTyped(TypedDiveFigure.WATER_TYPE)
                },
            )

        /** The tanks typed in whole, and those of which a size, a gas or a pressure was, by their number on the page. */
        private fun tanks(dive: ActivityDive): List<AddedName> =
            dive.tanks.orEmpty().mapIndexedNotNull { index, tank ->
                val number = numbered(index)
                when {
                    tank.isTyped(TypedTankFigure.TANK) ->
                        // A recorded gas with nothing but another mix typed is the gas edited, not a tank added.
                        AddedName(AppText.named("dive_tank_number", number), AppText.named("dive_name_tank", number)).takeIf {
                            tank.recorded?.gas == null || listOfNotNull(tank.volume, tank.startPressure, tank.endPressure).isNotEmpty()
                        }
                    tank.fillsIn() ->
                        AddedName(AppText.named("typed_first_tank_details", number), AppText.named("typed_tank_details", number))
                    else -> null
                }
            }

        private fun ActivityDiveTank.fillsIn(): Boolean =
            isTyped(TypedTankFigure.START_PRESSURE) ||
                isTyped(TypedTankFigure.END_PRESSURE) ||
                (isTyped(TypedTankFigure.VOLUME) && replacedSize() == null)

        private fun numbered(index: Int): AppText = AppText.written((index + 1).toString())
    }
}
