package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every string organization settings can choose exists (clubs/organization-accounts, dev/shared-display-text): the names aren't typed
 * resources, so the compiler can't say when one is missing.
 */
class OrganizationTextNamesTest {
    @Test
    fun everyOrganizationTextNamesAString() {
        val texts = OrganizationSettingsTexts
        val chosen =
            listOf(
                texts.title,
                texts.intro,
                texts.introBrand,
                texts.declare,
                texts.kindLabel,
                texts.about,
                texts.contact,
                texts.clubLabel,
                texts.clubNone,
                texts.clubHelp,
                texts.noClubs,
                texts.undeclareLine,
                texts.undeclare,
                texts.undeclareTitle,
                texts.undeclareBody,
                texts.undeclareConfirm,
                texts.publicNote,
                OrganizationTexts.linkClub,
                OrganizationTexts.clubWaiting(null),
                OrganizationTexts.clubWaiting("A club"),
                OrganizationTexts.clubWaitingHelp,
                OrganizationTexts.openSettings,
                OrganizationTexts.updatesEmpty,
                OrganizationTexts.updatesTab,
                OrganizationTexts.postsThrough("SLCo Parks Trails"),
                OrganizationTexts.clubLine(OrganizationKind.RACE_ORGANIZER, "Wasatch Racing"),
            ) +
                texts.kinds.flatMap { listOf(texts.kind(it), texts.kindHelp(it)) } +
                OrganizationClubNotice.Reason.entries.flatMap { reason ->
                    listOf(true, false).flatMap { linking ->
                        val notice = OrganizationClubNotice("did:plc:club", "SLCo Parks Trails", linking, reason)
                        listOfNotNull(notice.text, notice.help, notice.action)
                    }
                } +
                BrandReview.all.mapNotNull(OrganizationTexts::brandNotice).flatMap { listOf(it.title, it.body) } +
                listOfNotNull(texts.summary(null, known = true)) +
                texts.kinds.mapNotNull { texts.summary(it, known = true) }
        val missing = chosen.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
