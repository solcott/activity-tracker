package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import kotlinx.collections.immutable.persistentListOf

/**
 * Settings → Organization (clubs/organization-accounts): Salt Lake County Parks, a land manager whose staff post through SLCo Parks Trails.
 */
object OrganizationSettingsSamples {
    private val clubs =
        persistentListOf(
            OrganizationClubChoice("did:plc:slcoparkstrails", "SLCo Parks Trails"),
            OrganizationClubChoice("did:plc:lonepeak", "Lone Peak Runners"),
        )

    private val load = OrganizationSettingsLoad(declared = true, clubs = clubs)

    private fun declared(load: OrganizationSettingsLoad = this.load) =
        OrganizationSettingsState(
            content = ContentStates.loaded(load),
            declared = true,
            stored = true,
            kind = OrganizationKind.LAND_MANAGER,
            about =
                textFieldStateOf("Salt Lake County Parks & Recreation manages 70 miles of trails in the Wasatch foothills and Oquirrhs."),
            contact = textFieldStateOf("trails@slco.gov"),
            club = "did:plc:slcoparkstrails",
        )

    private fun edited() =
        declared()
            .copy(
                club = "did:plc:lonepeak",
                contact = textFieldStateOf("parks@slco.gov"),
                changes = persistentListOf(OrganizationSettingsTexts.clubLabel, OrganizationSettingsTexts.contact),
            )

    /** Trek Bicycle, a brand (clubs/organization-accounts): no club, its review at [review]. */
    private fun brand(review: String?) =
        OrganizationSettingsState(
            content = ContentStates.loaded(load.copy(handle = "trek.test")),
            declared = true,
            stored = true,
            kind = OrganizationKind.BRAND,
            about = textFieldStateOf("Bikes, gear and apparel since 1976."),
            contact = textFieldStateOf("https://trek.test"),
            brandReview = review,
        )

    val all: Map<String, OrganizationSettingsState>
        get() =
            contentSamples(OrganizationSettingsLoad(), load) { content ->
                // The form shows only once the load says what's stored, as the presenter fills it then.
                if (content.data.declared) declared().copy(content = content) else OrganizationSettingsState(content = content)
            }

    /**
     * Beyond [all]: not an organization yet, one with its contact and club changed (the save bar naming them), asking before dropping those
     * changes, one with no club chosen, no clubs to choose, a failed save, asking before stopping, and after a save whose clubs' own
     * profiles didn't follow: the chosen club needing a sign-in as it and the club left still naming it; and a brand at each review status,
     * and a land manager switching to Brand.
     */
    val variants: Map<String, OrganizationSettingsState>
        get() =
            mapOf(
                "notDeclared" to OrganizationSettingsState(content = ContentStates.loaded(load.copy(declared = false))),
                // The account's name is reserved for someone else (identity/reserved-names): the notice with Edit profile.
                "reservedName" to declared(load.copy(reservedName = "Specialized", handle = "spesh.bsky.social")),
                "edited" to edited(),
                "confirmingDiscard" to edited().copy(confirmDiscard = true),
                "noClubChosen" to declared().copy(club = null),
                "noClubs" to declared(load.copy(clubs = persistentListOf())).copy(club = null),
                "saveFailed" to declared().copy(error = UiError(UiError.Kind.SaveOrganization, DataError.Network)),
                "confirmingUndeclare" to declared().copy(confirmingUndeclare = true),
                "brandWaitingForDomain" to brand(BrandReview.WAITING_FOR_DOMAIN),
                "brandWaitingForReview" to brand(BrandReview.WAITING_FOR_REVIEW),
                "brandDeclined" to brand(BrandReview.DECLINED),
                "brandApproved" to brand(BrandReview.APPROVED),
                // A land manager switching to Brand before saving: the club strip goes, and the save bar names the kind
                // and the club it drops.
                "switchingToBrand" to
                    declared()
                        .copy(
                            kind = OrganizationKind.BRAND,
                            changes = persistentListOf(OrganizationSettingsTexts.kindLabel, OrganizationSettingsTexts.clubLabel),
                        ),
                // A league verifying its teams, as NICA's scope lets a league do (a land manager verifies no leagues).
                "verifies" to
                    declared()
                        .copy(
                            kind = OrganizationKind.LEAGUE,
                            about = textFieldStateOf("High school mountain biking across Utah."),
                            contact = textFieldStateOf("info@utahmtb.org"),
                            club = "did:plc:lonepeak",
                            vouchScope = VerifiedOrganizationsSamples.scope,
                        ),
                "clubOwed" to
                    declared()
                        .copy(
                            clubNotices =
                                persistentListOf(
                                    OrganizationClubNotice(
                                        "did:plc:lonepeak",
                                        "Lone Peak Runners",
                                        linking = false,
                                        reason = OrganizationClubNotice.Reason.Failed,
                                    ),
                                    OrganizationClubNotice(
                                        "did:plc:slcoparkstrails",
                                        "SLCo Parks Trails",
                                        linking = true,
                                        reason = OrganizationClubNotice.Reason.NoSession,
                                    ),
                                ),
                        ),
            )
}
