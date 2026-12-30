package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ErrorTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Every string the race texts choose exists (dev/shared-display-text): the band, the page's cards, the board and the Race card. */
class RaceTextNamesTest {
    @Test
    fun everyNameTheRaceTextsChooseHasItsString() {
        val texts = bandTexts() + pageTexts() + boardTexts() + formTexts() + fixedTexts() + grantTexts()
        val known = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = texts.flatMap(::names).distinct().filterNot { it in known }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun bandTexts(): List<AppText> {
        val event = RaceSamples.classic.copy(race = fakeRaceView())
        val race = event.race!!
        val times =
            listOf(race.windowStart - 3.days, race.windowStart - 5.hours, race.windowStart - 20.minutes, race.windowStart, race.windowEnd)
        return (times + listOf(null)).flatMap { now ->
            RaceState.all
                .mapNotNull { state -> RaceTexts.band(event.copy(race = race.copy(state = state)), now) }
                .flatMap {
                    listOfNotNull(it.title, it.line)
                }
        } +
            RaceTexts.windowLine(event, race.copy(windowEnd = race.windowStart + 14.days)) +
            RaceTexts.courseOpen(event, race.copy(windowEnd = race.windowStart + 14.days)) +
            RaceTexts.listed(race.copy(listedCount = 0)) +
            listOfNotNull(
                ClubEventTexts.raceMark(event),
                ClubEventTexts.liveMark(RaceSamples.liveCard, RaceSamples.liveCard.startsAt + 1.hours)?.text,
            )
    }

    private fun pageTexts(): List<AppText> =
        RaceSamples.page.values.flatMap { page ->
            listOfNotNull(
                page.dateLine,
                page.kindLine,
                page.raceBand?.title,
                page.raceBand?.line,
                page.raceMark,
                page.resultsNote,
                page.resultsEmpty,
            ) +
                page.course.flatMap { segment -> UnitSystem.entries.map { RaceTexts.length(segment, it) } } +
                page.topResults.flatMap { listOf(RaceTexts.time(it.finish), RaceTexts.day(it.finish)) }
        }

    private fun boardTexts(): List<AppText> =
        (RaceSamples.board.values + RaceSamples.boardVariants.values).flatMap { board ->
            listOfNotNull(board.title, board.gap, board.ownRank, board.noticeLine) +
                board.entries.items.flatMap { listOf(board.rank(it), board.time(it), board.day(it)) } +
                listOfNotNull(board.filters.typeChoice, board.filters.scopeChoice, board.filters.ageGroupChoice, board.filters.genderChoice)
                    .flatMap { choice -> choice.options.map { it.label } + choice.label } +
                UnitSystem.entries.flatMap { units -> board.filters.weightClassChoice(units).options.map { it.label } }
        }

    private fun formTexts(): List<AppText> =
        RaceSamples.edit.values.flatMap { form ->
            listOfNotNull(
                form.held,
                form.raceHeld,
                form.courseSummary,
                form.windowSummary,
                form.copy(windowEndDate = form.windowStartDate.plusDays(1)).windowSummary,
                form.windowStartText,
                form.windowEndText,
                form.courseSearchNote,
                form.copy(windowEndMinute = form.windowStartMinute).raceHeld,
                form.copy(windowEndDate = form.windowStartDate.plusDays(40)).raceHeld,
            ) +
                form.course.flatMap {
                    listOf(RaceTexts.add(it.name), RaceTexts.moveUp(it.name), RaceTexts.moveDown(it.name), RaceTexts.remove(it.name))
                } +
                UnitSystem.entries.flatMap { units -> form.course.map { it.length(units) } }
        }

    /** The Course closures row and sheet (segments/trail-updates): every state's badge, the samples' lines and the fixed words. */
    private fun grantTexts(): List<AppText> =
        CourseGrantTexts.states.flatMap { listOf(CourseGrantTexts.badge(it).text, CourseGrantTexts.intro(it)) } +
            listOf("landManager", "steward").map(CourseGrantTexts::role) +
            CourseGrantSamples.all.values.flatMap { form ->
                listOfNotNull(
                    form.grantBadge.text,
                    form.grantRowLine,
                    form.grantWindowText,
                    form.raceHeld,
                    form.copy(grantAsked = true, grantContact = textFieldStateOf("")).raceHeld,
                    form.copy(grantAsked = true, grantContact = textFieldStateOf("x".repeat(400))).raceHeld,
                ) + form.crossings.map { it.line }
            } +
            listOf(
                CourseGrantTexts.title,
                CourseGrantTexts.verifyFirst,
                CourseGrantTexts.verifyFirstLine,
                CourseGrantTexts.crosses,
                CourseGrantTexts.crossesNone,
                CourseGrantTexts.window,
                CourseGrantTexts.grace,
                CourseGrantTexts.contact,
                CourseGrantTexts.contactHint,
                CourseGrantTexts.about,
                CourseGrantTexts.aboutHint,
                CourseGrantTexts.ask,
                CourseGrantTexts.withdraw,
                CourseGrantTexts.onSave,
                AppText.named(ErrorTexts.kindName(UiError.Kind.LoadCourseCrossings)),
            )

    private fun fixedTexts(): List<AppText> =
        listOf(
            RaceTexts.live,
            RaceTexts.results,
            RaceTexts.showMe,
            RaceTexts.showMeAction,
            RaceTexts.notShown,
            RaceTexts.moved,
            RaceTexts.movedLine,
            RaceTexts.footnote,
            RaceTexts.thisIsARace,
            RaceTexts.thisIsARaceLine,
            RaceTexts.course,
            RaceTexts.courseNone,
            RaceTexts.courseSearch,
            RaceTexts.courseSearchNone,
            RaceTexts.window,
            RaceTexts.windowStarts,
            RaceTexts.windowEnds,
            RaceTexts.resultsOpen,
            RaceTexts.allResults,
            RaceTexts.you,
            RaceTexts.boardEmpty,
            RaceTexts.none,
            RaceTexts.badge,
            RaceTexts.courseSummary(0),
            RaceTexts.notShownLine(fakeRaceFinish(7_110)),
            AppText.named(ErrorTexts.kindName(UiError.Kind.SaveRaceChoice)),
            AppText.named(ErrorTexts.kindName(UiError.Kind.LoadRaceBoard)),
        )

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names) + listOfNotNull(text.fallback).flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}

private fun kotlinx.datetime.LocalDate.plusDays(days: Int): kotlinx.datetime.LocalDate =
    kotlinx.datetime.LocalDate.fromEpochDays(toEpochDays() + days)
