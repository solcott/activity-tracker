package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string Manage club, Create club and Invite people choose exists (redesign-club-management, dev/shared-display-text). */
class ClubManageTextNamesTest {
    @Test
    fun everyNameManagingAClubChoosesHasItsString() {
        val owner = ClubSettingsSamples.all.getValue(SampleKind.LOADED)
        val club = checkNotNull(owner.view)
        val create = CreateClubSamples.all.values
        val invite = ClubInvitePeopleSamples.all.values
        val texts =
            listOfNotNull(
                ClubSettingsTexts.ruleSheetTitle(editing = true),
                ClubSettingsTexts.ruleSheetTitle(editing = false),
                ClubSettingsTexts.waiting(2),
                ClubSettingsTexts.waitingLabel(1),
                ClubSettingsTexts.requestsTitle(2),
                ClubSettingsTexts.noRequests,
                ClubSettingsTexts.decline,
                ClubSettingsTexts.approve,
                ClubSettingsTexts.invitesTitle(2),
                ClubSettingsTexts.noInvites,
                ClubSettingsTexts.invitePeople,
                ClubSettingsTexts.revoke,
                ClubSettingsTexts.membersTitle(3),
                ClubSettingsTexts.memberFilterHint,
                ClubSettingsTexts.noMembersMatch,
                ClubSettingsTexts.title(club),
                ClubSettingsTexts.title(null),
                ClubSettingsTexts.profileLine(club),
                ClubSettingsTexts.rulesTitle(0),
                ClubSettingsTexts.rulesTitle(2),
                ClubSettingsTexts.rulesLine,
                ClubSettingsTexts.discussionsLine(true),
                ClubSettingsTexts.discussionsLine(false),
                ClubSettingsTexts.deleteLine,
                ClubSettingsTexts.handOver,
                ClubSettingsTexts.handOverLine,
            ) +
                ClubSettingsPart.entries.map(ClubSettingsTexts::part) +
                owner.members.flatMap {
                    listOfNotNull(ClubSettingsTexts.memberBadge(it, owner.viewer), ClubSettingsTexts.memberActions(it))
                } +
                create.flatMap { listOf(CreateClubTexts.about(it), CreateClubTexts.barTitle(it.editing), CreateClubTexts.barLine(it)) } +
                listOf(CreateClubTexts.photoAction(true), CreateClubTexts.photoAction(false)) +
                CreateClubTexts.kindOptions.flatMap { listOfNotNull(it.title, it.line) } +
                invite.flatMap {
                    listOf(ClubInvitePeopleTexts.title(it.clubName), it.emptyText) + it.sections.map { group -> group.title }
                } +
                ClubInviteAction.entries.map(ClubInvitePeopleTexts::action)
        val known = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = texts.flatMap(::names).distinct().filterNot { it in known || it.startsWith("segment_sport_") }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
