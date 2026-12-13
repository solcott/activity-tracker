package io.github.solcott.activitytracker.app.feedfilter

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.sport.SportCategory
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.datetime.LocalDate

/** The feed filter bar's chips (dev/shared-display-text, "The feed filter bar's chips read the same in both UIs"). */
class FeedFilterTextsTest {
    private val ride = ActivityType(Sport.RIDE)
    private val trail = ActivityType(Sport.RUN, "trail")
    private val track = ActivityType(Sport.RUN, "track")

    @Test
    fun aPartPickedCategorySaysHowManyOfItsTypes() {
        val running =
            CategorySelection(SportCategory.Running, persistentListOf(ActivityType(Sport.RUN), trail, track), Selection.Partial, 2)

        assertEquals(
            AppText.named("feed_filter_category_picked", AppText.written("2"), AppText.written("3")),
            FeedFilterTexts.categoryPicked(running),
        )
    }

    @Test
    fun aWholeOrUnpickedCategorySaysNothingBesideItsMark() {
        val types = persistentListOf(ActivityType(Sport.RUN), trail)

        assertNull(FeedFilterTexts.categoryPicked(CategorySelection(SportCategory.Running, types, Selection.All, 2)))
        assertNull(FeedFilterTexts.categoryPicked(CategorySelection(SportCategory.Running, types, Selection.None, 0)))
    }

    @Test
    fun noTypeIsAllTypes() {
        assertEquals(AppText.named("feed_filter_all_types"), FeedFilterTexts.types(FeedFilter.Default))
    }

    @Test
    fun oneTypeIsThatType() {
        assertEquals(LabelText.activityType(trail), FeedFilterTexts.types(FeedFilter(persistentSetOf(trail))))
    }

    @Test
    fun severalTypesAreTheFirstBySportAndHowManyMore() {
        val text = FeedFilterTexts.types(FeedFilter(persistentSetOf(track, trail, ride)))

        assertEquals(
            AppText.Plural("feed_filter_types_more", 2, persistentListOf(LabelText.activityType(ride), AppText.written("2"))),
            text,
        )
    }

    @Test
    fun eachRangeHasItsWords() {
        assertEquals(AppText.named("feed_filter_any_time"), FeedFilterTexts.range(null))
        assertEquals(
            AppText.Plural("feed_filter_last_days", 30, persistentListOf(AppText.written("30"))),
            FeedFilterTexts.range(DateRange.LastDays(30)),
        )
        assertEquals(AppText.named("feed_filter_this_year"), FeedFilterTexts.range(DateRange.ThisYear))
        assertEquals(
            AppText.range(DateText.date(2026, 3, 1), DateText.date(2026, 3, 15)),
            FeedFilterTexts.range(DateRange.Custom(LocalDate(2026, 3, 1), LocalDate(2026, 3, 15))),
        )
    }

    @Test
    fun theDateMenuOffersAnyTimeThenThePresets() {
        assertEquals(listOf(null) + DateRange.Presets, FeedFilterTexts.rangeChoices().map { it.range })
    }

    @Test
    fun aPickedTypeOrItsSportIsAllAndASportWithSomeSubSportsIsPart() {
        val picker = TypePickerState(persistentSetOf(trail, ride), persistentListOf(), persistentListOf())

        assertEquals(Selection.All, picker.selectionOf(trail))
        assertEquals(Selection.All, picker.selectionOf(ActivityType(Sport.RIDE, "gravel")))
        assertEquals(Selection.Partial, picker.selectionOf(ActivityType(Sport.RUN)))
        assertEquals(Selection.None, picker.selectionOf(track))
    }

    @Test
    fun theChosenRangeIsItsPlaceInTheMenuAndCustomFollowsThePresets() {
        assertEquals(0, FeedFilterTexts.chosenRange(null))
        assertEquals(2, FeedFilterTexts.chosenRange(DateRange.LastDays(30)))
        assertEquals(3, FeedFilterTexts.chosenRange(DateRange.ThisYear))
        assertEquals(4, FeedFilterTexts.chosenRange(DateRange.Custom(LocalDate(2026, 3, 1), LocalDate(2026, 3, 2))))
    }

    @Test
    fun theHeadersButtonNamesBothFilters() {
        assertEquals(
            AppText.dotted(AppText.named("feed_filter_all_types"), AppText.named("feed_filter_any_time")),
            FeedFilterTexts.summary(FeedFilter.Default),
        )
        assertEquals(
            AppText.dotted(LabelText.activityType(ride), AppText.named("feed_filter_any_time")),
            FeedFilterTexts.summary(FeedFilter(persistentSetOf(ride))),
        )
    }
}
