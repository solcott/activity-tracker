package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.calendar.DateRange
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.calendar.RangePick
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant

/** feed/batch-import: the month grid over a batch, its range with the filters, why each duplicate is one, and what saving does. */
class BatchCalendarTest {
    private val ride = ActivityType(Sport.RIDE)

    private fun startAt(local: String, offsetMinutes: Int = 0) =
        ImportStart(
            LocalDateTime.parse(local.replace(' ', 'T')).toInstant(UtcOffset(seconds = offsetMinutes * 60)).epochSeconds,
            offsetMinutes,
        )

    private fun row(index: Int, start: String, duplicate: DuplicateInfo? = null, selected: Boolean = duplicate == null, offset: Int = 0) =
        ImportRow(
            index = index,
            title = null,
            defaultTitle = DefaultTitle(PartOfDay.Morning, ride),
            type = ride,
            start = startAt(start, offset),
            month = LocalDate.parse(start.take(7) + "-01"),
            elapsed = 52.minutes,
            distanceMeters = 42_300.0,
            device = "Edge 840",
            fileName = "ride.fit",
            selected = selected,
            duplicate = duplicate,
        )

    private fun dup(action: DuplicateAction = DuplicateAction.Combine, inBatch: Int? = null, exact: Boolean = false, hours: Int = 0) =
        DuplicateInfo(
            existing = if (inBatch == null) ExistingActivityPreview("Lunch loop", startAt("2024-09-17 12:00"), "Fenix 7") else null,
            inBatchIndex = inBatch,
            hoursApart = hours,
            action = action,
            actions = persistentListOf(DuplicateAction.Ignore, DuplicateAction.ImportAnyway, DuplicateAction.Combine),
            exactCopy = exact,
        )

    /** A Garmin export's September: 12 new rides, one a day from the 2nd, and a duplicate on the 17th; and one ride in October. */
    private val september =
        ImportBatch(
            rows =
                ((0 until 12).map { row(it, "2024-09-${(2 + it * 2).toString().padStart(2, '0')} 07:00") } +
                        row(12, "2024-09-17 12:01", dup()) +
                        row(13, "2024-10-03 07:00"))
                    .toImmutableList(),
        )

    private val sep17 = LocalDate(2024, 9, 17)
    private val sep21 = LocalDate(2024, 9, 21)

    @Test
    fun theGridStepsThroughTheMonthsThatHoldActivities() {
        assertEquals(listOf(LocalDate(2024, 9, 1), LocalDate(2024, 10, 1)), BatchCalendar.months(september))
        assertEquals(LocalDate(2024, 9, 1), BatchCalendar.month(september))
        assertEquals(LocalDate(2024, 10, 1), BatchCalendar.step(september, forward = true))
        assertNull(BatchCalendar.step(september, forward = false))
    }

    @Test
    fun aDuplicatesDayIsMarkedApartFromNewOnes() {
        val cells = BatchCalendar.cells(september)
        val seventeenth = cells.single { it.date == sep17 }.marks!!
        assertTrue(seventeenth.diamond)
        assertEquals(1, seventeenth.decisions)
        val second = cells.single { it.date == LocalDate(2024, 9, 2) }.marks!!
        assertTrue(second.dot && !second.diamond)
        // September 2024 starts on a Sunday: six blanks before it, Monday first.
        assertEquals(6, cells.takeWhile { it.date == null }.size)
        assertEquals(0, cells.size % 7)
    }

    @Test
    fun anActivityIsOnItsOwnClocksDay() {
        // 23:30 in UTC-7 is the next morning in UTC: the athlete's day is the 17th.
        assertEquals(sep17, BatchCalendar.day(row(0, "2024-09-17 23:30", offset = -420)))
    }

    @Test
    fun everyActivityIsListedUntilARangeIsTapped() {
        assertEquals(14, september.shown.size)
        assertNull(BatchCalendar.shownCount(september))
    }

    @Test
    fun aRangeShowsItsActivitiesAndSaysHowMany() {
        val week = september.copy(pick = RangePick.None.tap(sep17).tap(sep21))
        assertEquals(DateRange(sep17, sep21), week.pick.range)
        // The 18th's and 20th's rides, and the 17th's duplicate.
        assertEquals(setOf(8, 9, 12), week.shown.map { it.index }.toSet())
        assertEquals(MonthGrid.shown(3, 14), BatchCalendar.shownCount(week))
        val cells = BatchCalendar.cells(week)
        assertTrue(cells.single { it.date == sep17 }.rangeEnd)
        assertTrue(cells.single { it.date == LocalDate(2024, 9, 19) }.inRange)
    }

    @Test
    fun theRangeCombinesWithEachFilter() {
        val week = september.copy(pick = RangePick(range = DateRange(sep17, sep21)))
        assertEquals(3, week.copy(filter = BatchFilter.All).shown.size)
        assertEquals(listOf(12), week.copy(filter = BatchFilter.Duplicates).shown.map { it.index })
        assertEquals(2, week.copy(filter = BatchFilter.New).shown.size)
    }

    @Test
    fun theRangeTappedBackwardsIsTheSame() {
        assertEquals(DateRange(sep17, sep21), RangePick.None.tap(sep21).tap(sep17).range)
        assertEquals(DateRange(sep17, sep17), RangePick.None.tap(sep17).range, "one tap shows that day while the other end is chosen")
    }

    @Test
    fun theRangeChipNamesItsDays() {
        assertEquals(
            AppText.named(
                "month_grid_range",
                AppText.named("zones_history_date_short", AppText.named("month_short_9"), AppText.written("17")),
                AppText.written("21"),
            ),
            MonthGrid.rangeLabel(DateRange(sep17, sep21)),
        )
    }

    @Test
    fun eachDuplicateSaysWhy() {
        assertEquals(AppText.named("import_reason_exact_copy"), BatchCalendar.reason(dup(exact = true)))
        assertEquals(AppText.named("import_reason_twice_in_batch"), BatchCalendar.reason(dup(inBatch = 1)))
        assertEquals(AppText.named("import_reason_hours_apart"), BatchCalendar.reason(dup(hours = 7)))
        assertEquals(AppText.named("import_reason_other_device"), BatchCalendar.reason(dup()))
    }

    /** feed/batch-import, Changing one choice: 11 new and 2 combined with 1 ignored, then the ignored one imported anyway. */
    @Test
    fun theSaveSummaryCountsWhatSavingDoes() {
        val rows =
            (0 until 11).map { row(it, "2024-09-${(2 + it).toString().padStart(2, '0')} 07:00") } +
                row(11, "2024-09-20 07:00", dup(), selected = true) +
                row(12, "2024-09-21 07:00", dup(), selected = true) +
                row(13, "2024-09-22 07:00", dup(DuplicateAction.Ignore), selected = false)
        val batch = ImportBatch(rows.toImmutableList())
        assertEquals(13, batch.selectedCount)
        assertEquals(11, batch.newToSave)
        assertEquals(2, batch.combinedToSave)
        assertEquals(1, batch.ignoredCount)
        // The publish bar (adopt-save-bar): "13 to save" over the rest, and "Save 13".
        assertEquals(AppText.count("import_summary_to_save", 13), ImportActivityTexts.batchSaveTitle(batch))
        assertEquals(
            AppText.dotted(
                AppText.dotted(AppText.count("import_summary_new", 11), AppText.count("import_summary_combined", 2)),
                AppText.count("import_summary_ignored", 1),
            ),
            ImportActivityTexts.batchSaveParts(batch),
        )
        val state =
            ImportActivityState(
                reading = false,
                preview = null,
                type = ActivityTypeField(ActivityType(Sport.RIDE), persistentListOf()),
                title = textFieldStateOf(),
                defaultTitle = null,
                saving = false,
                error = null,
                batch = batch,
                eventSink = {},
            )
        assertEquals(ImportActivityTexts.batchSaveTitle(batch), state.publishTitle)
        assertEquals(ImportActivityTexts.batchSaveParts(batch), state.publishLine)
        assertEquals(AppText.count("import_batch_save", 13), state.publishLabel)
        assertTrue(state.canPublish)

        val anyway =
            ImportBatch(
                (rows.dropLast(1) + row(13, "2024-09-22 07:00", dup(DuplicateAction.ImportAnyway), selected = true)).toImmutableList(),
            )
        assertEquals(14, anyway.selectedCount)
        assertEquals(12, anyway.newToSave)
        assertEquals(2, anyway.combinedToSave)
        assertEquals(0, anyway.ignoredCount)
    }

    @Test
    fun theBannerCountsTheDuplicates() {
        assertEquals(AppText.count("import_duplicates_need_look", 1), BatchCalendar.duplicatesBanner(september))
        assertNull(BatchCalendar.duplicatesBanner(ImportBatch(persistentListOf(row(0, "2024-09-02 07:00")))))
    }
}
