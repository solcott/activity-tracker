package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/** Every string the club event texts choose exists (dev/shared-display-text), for the Events tab, the event page and the form. */
class ClubEventTextNamesTest {
    @Test
    fun everyNameTheEventTextsChooseHasItsString() {
        val texts = eventTexts() + fixedTexts() + pageTexts() + formTexts() + notes()
        val known = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = texts.flatMap(::names).distinct().filterNot { it in known }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun eventTexts(): List<AppText> {
        val events = ClubEventSamples.upcoming + ClubEventSamples.past + ClubEventSamples.seriesDates
        return events.flatMap { event ->
            val block = ClubEventTexts.dateBlock(event)
            listOfNotNull(
                block.weekday,
                block.month,
                block.phrase,
                ClubEventTexts.timeSpan(event),
                ClubEventTexts.ownTime(event, TimeZone.of("America/Los_Angeles")),
                ClubEventTexts.ownTimeSpan(event, TimeZone.of("America/Los_Angeles")),
                ClubEventTexts.dateLine(event),
                ClubEventTexts.answerBadge(event),
                ClubEventTexts.seriesEvery(event),
                ClubEventTexts.moreDates(event),
            ) + ClubEventTexts.badges(event).map { it.text }
        }
    }

    private fun fixedTexts(): List<AppText> =
        ClubEventKind.all.map(ClubEventTexts::kind) +
            listOf(
                ClubEventTexts.cancelled,
                ClubEventTexts.going,
                ClubEventTexts.ownTimeLabel,
                ClubEventTexts.waitlistPlace(2),
                ClubEventTexts.meetHere,
                ClubEventTexts.upcoming,
                ClubEventTexts.past,
                ClubEventTexts.newEvent,
                ClubEventTexts.empty,
                ClubEventTexts.pastEmpty,
                ClubEventTexts.off,
                ClubEventTexts.turnOnNote,
                ClubEventTexts.turnOn,
                ClubEventTexts.seriesDates,
                ClubEventTexts.comingUp,
                ClubPageTexts.tab(ClubTab.Events),
            )

    private fun pageTexts(): List<AppText> =
        (ClubEventSamples.event.values + ClubEventSamples.eventVariants.values).flatMap { page ->
            listOfNotNull(
                page.cancelledLine,
                page.barLine,
                page.groupChip,
                page.dateLine,
                page.kindLine,
                page.allAttendees,
                page.addToCalendar,
                page.unavailable,
                page.meetingCircle?.label,
            ) +
                page.answerLabels +
                page.badges.map { it.text } +
                page.attendeeSections.mapNotNull { it.title } +
                ClubEventConfirm.entries.flatMap { listOf(page.confirmTitle(it), page.confirmBody(it)) }
        }

    /** Each reason the bar gives for holding Save back, from a filled form with one piece wrong. */
    private fun heldTexts(): List<AppText> {
        val ready = ClubEventSamples.filled()
        return listOfNotNull(
            ready.copy(title = textFieldStateOf("")).held,
            ready.copy(title = textFieldStateOf("x".repeat(1_000))).held,
            ready.copy(about = textFieldStateOf("x".repeat(10_000))).held,
            ready.copy(sportGroup = null).held,
            ready.copy(durationMinutes = 0).held,
            ready.copy(pinLat = null).held,
            ready.copy(meetingName = textFieldStateOf("")).held,
            ready.copy(cap = 0).held,
            ready.copy(paceGroups = List(50) { ready.paceGroups.first() }.toImmutableList()).held,
            ready.copy(paceGroups = persistentListOf(ready.paceGroups.first().copy(name = textFieldStateOf("")))).held,
        )
    }

    private fun formTexts(): List<AppText> =
        heldTexts() +
            ClubEventSamples.edit.values.flatMap { form ->
                listOf(
                    form.pageTitle,
                    form.publishTitle,
                    form.publishLine,
                    form.publishLabel,
                    form.durationText,
                    form.zoneLine,
                    form.kindSummary,
                    form.copy(sportGroup = SegmentSportGroup.RIDE).kindSummary,
                    form.whenSummary,
                    form.meetingSummary,
                    form.paceGroupsSummary,
                    form.capText,
                    form.routeText,
                    form.routeNone,
                    form.capNone,
                    form.startText,
                    form.dateText,
                    form.durationLabel(45),
                    form.durationLabel(90),
                ) +
                    form.scopeLabels +
                    UnitSystem.entries.flatMap { units ->
                        listOf(form.paceLabel(null, units)) +
                            listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN).map { sport ->
                                form.copy(sportGroup = sport).paceLabel(form.copy(sportGroup = sport).paceOptions(units).first(), units)
                            }
                    }
            }

    private fun notes(): List<AppText> =
        ClubEventSamples.variants.values.mapNotNull { it.eventsNote } +
            listOfNotNull(ClubEventSamples.events.getValue(SampleKind.LOADED).eventsNote)

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
