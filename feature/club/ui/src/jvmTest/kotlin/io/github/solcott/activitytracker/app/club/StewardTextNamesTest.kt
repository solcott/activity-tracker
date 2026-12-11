package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.segment.PostAsClub
import io.github.solcott.activitytracker.app.segment.TrailStewardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Every string the trail steward texts choose exists (dev/shared-display-text): the Trail and Segment pages' steward parts
 * ([TrailStewardTexts]), Our trails and Manage club's Stewardship section ([ClubStewardTexts]), the status sheet and the application.
 */
class StewardTextNamesTest {
    private val now = Instant.parse("2026-04-20T15:00:00Z")
    private val zone = TimeZone.UTC
    private val club =
        TrailClubView(
            Did("did:plc:draper"),
            handle = Handle("drapertrails.org"),
            displayName = "Draper Trail Alliance",
            domain = Handle("drapertrails.org"),
        )
    private val update = AtUri("at://did:plc:draper/app.activitytracker.club.trailUpdate/3k")

    @Test
    fun everyNameTheStewardTextsChooseHasItsString() {
        val known = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = (pageTexts() + clubTexts() + sheetTexts()).flatMap(::names).distinct().filterNot { it in known }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun pageTexts(): List<AppText> {
        val closed =
            TrailStewardship(
                club,
                status = StewardStatus(OfficialTrailState.CLOSED, setAt = now - 2.days, update = update, reopensAt = now + 9.days),
                tags = listOf("muddy"),
                tagsAt = now,
            )
        val open = closed.copy(status = StewardStatus(OfficialTrailState.OPEN, setAt = now - 2.days, update = update))
        val official = OfficialStatus(OfficialTrailState.CLOSED, checkedAt = now, source = "Draper City")
        val workday =
            TrailWorkdayView(
                update,
                club = club,
                name = "Bridge approach",
                startsAt = now + 6.days,
                timeZone = "America/Denver",
                goingCount = 9,
            )
        val card = TrailStewardTexts.card(official, open, workday, now, zone)!!
        val line = TrailStewardTexts.line(closed)
        return TrailStewardTexts.statusLines(null, closed, now, zone).flatMap { listOfNotNull(it.title, it.source) } +
            card.lines.map { it.title } +
            listOfNotNull(card.tagsLine, card.workday?.title, card.workday?.line, card.workday?.helpOut) +
            listOfNotNull(line.text, line.spoken, line.badge, TrailStewardTexts.segmentRow(closed)) +
            listOf(
                TrailStewardTexts.statusTitle(StewardStatus(OfficialTrailState.CLOSED, setAt = now, update = update), now, zone),
                ClubStewardTexts.rowLine(null, emptyList(), null, now),
                ClubStewardTexts.rowLine(null, emptyList(), now - 2.days, now),
                ClubStewardTexts.until(
                    StewardStatus(OfficialTrailState.CLOSED, setAt = now, update = update, reopensAt = now + 3.days),
                    now,
                    zone,
                )!!,
                TrailStewardTexts.workdayTitle(workday, now, TimeZone.UTC),
                ClubStewardTexts.postedAs("Draper Trail Alliance", null, now.toLocalDateTime(zone).date),
                ClubStewardTexts.postedAs(
                    "Draper Trail Alliance",
                    (now + 9.days).toLocalDateTime(zone).date,
                    now.toLocalDateTime(zone).date,
                ),
                PostAsClub("did:plc:draper", "Draper Trail Alliance").label,
                AppText.named("trail_report_from_club", AppText.written("Draper Trail Alliance")),
            )
    }

    private fun clubTexts(): List<AppText> {
        val views = ClubStewardshipState.all.map { ClubStewardshipView(it, trailCount = 14, appliedAt = now, decidedAt = now) }
        return views.flatMap { v -> listOf(false, true).map { ClubStewardTexts.trailsLine(v, it, zone) } } +
            listOf(false, true).map { ClubStewardTexts.trailsLine(null, it, zone) } +
            listOfNotNull(ClubStewardTexts.badge(views.first { it.state == ClubStewardshipState.APPROVED })) +
            listOf(
                ClubStewardTexts.postToSeveral,
                ClubStewardTexts.noTrails,
                ClubStewardTexts.severalTitle(3),
                ClubStewardTexts.sectionTitle,
                ClubStewardTexts.domainTitle,
                ClubStewardTexts.useOwnDomain,
                ClubStewardTexts.domainVerified("drapertrails.org"),
                ClubStewardTexts.trailsTitle,
                ClubStewardTexts.postersTitle,
                ClubStewardTexts.postersLine,
                ClubStewardTexts.sectionNote,
                ClubPageTexts.tab(ClubTab.Trails),
            )
    }

    private fun sheetTexts(): List<AppText> {
        val groups = ClubTrailGroups()
        val sheet =
            TrailStatusSheet(
                AppText.written("Corner Canyon"),
                subjects = persistentListOfOne(),
                notice = textFieldStateOf(""),
                postedAs = AppText.written(""),
            )
        val row =
            ClubTrailRow(
                "at://x",
                "path",
                "Corner Canyon",
                closed = true,
                AppText.named("steward_closed"),
                AppText.named("steward_no_update"),
            )
        val setup = listOf(null, true, false).map { DomainSetup("did:plc:draper", textFieldStateOf(""), ready = it) }
        val application = StewardshipApplicationState("did:plc:draper")
        val trail = ApplicationTrail("at://did:plc:importer/app.activitytracker.feed.path/clark", "Clark's Trail", picked = true)
        val ready = application.copy(picked = persistentListOf(trail), textsFit = true)
        return listOf(groups.closedHeading, groups.openHeading, row.spoken, row.changeStatus) +
            listOf(
                sheet.openLabel,
                sheet.closedLabel,
                sheet.reopensLabel,
                sheet.noticeLabel,
                sheet.noticeHint,
                sheet.post,
                sheet.reopensText,
            ) +
            setup.flatMap { listOfNotNull(it.result, it.intro, it.check, it.use) } +
            listOf(
                application.areaLine,
                application.copy(area = io.github.solcott.activitytracker.lexicon.app.ClubArea(0, 0, 1, 1)).areaLine,
                application.visibleNote,
                application.publishTitle,
                application.publishLabel,
            ) +
            listOfNotNull(
                // Each reason the bar gives for holding Submit, then what a ready application asks for.
                application.publishLine,
                ready.copy(textsFit = false).publishLine,
                ready.copy(needsClubSignIn = true).publishLine,
                ready.copy(picked = List(501) { trail }.toImmutableList()).publishLine,
                ready.publishLine,
            ) +
            STATIC.map { AppText.named(it) }
    }

    private fun persistentListOfOne() = kotlinx.collections.immutable.persistentListOf("at://x")

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }

    private companion object {
        /** The labels the UIs name directly. */
        val STATIC =
            listOf(
                "steward_domain_field",
                "steward_domain_record_name",
                "steward_domain_record_value",
                "steward_apply_title",
                "steward_apply_trails",
                "steward_apply_search",
                "steward_apply_area",
                "steward_use_area",
                "steward_clear_area",
                "steward_apply_about",
                "steward_apply_relationship",
                "steward_apply_contact",
                "steward_apply_submit",
                "steward_apply_jurisdiction",
                "steward_apply_jurisdiction_help",
                "steward_publish_needs_jurisdiction",
                "steward_apply_as_land_manager",
                "steward_org_unlinked",
                "org_settings_title",
                "org_staff_of",
            )
    }
}
