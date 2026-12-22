package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.VouchRefusal
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Verified organizations (clubs/delegated-verification): NICA, trusted for leagues and teams in Utah with one level of delegation,
 * verifying the Utah League, a team and a renamed team.
 */
object VerifiedOrganizationsSamples {
    val scope: VouchScope =
        VouchScope(
            root = Did("did:plc:nica"),
            rootName = "NICA",
            kinds = listOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM),
            regionName = "Utah",
            delegateKinds = listOf(OrganizationKind.TEAM),
        )

    @Suppress("LongParameterList") // One knob per way a sample row differs.
    private fun vouch(did: String, handle: String, name: String, kind: String, relation: String, status: String = VouchStatus.COUNTED) =
        OwnVouch(
            subject = Did(did),
            handle = Handle(handle),
            kind = kind,
            isClub = true,
            relation = relation,
            createdAt = Fixed.NOW,
            vouchedHandle = Handle(handle),
            vouchedName = if (status == VouchStatus.RENAMED) "Park City MTB" else name,
            vouchedKind = kind,
            status = status,
            displayName = name,
        )

    val vouches: ImmutableList<OwnVouch> =
        persistentListOf(
            vouch("did:plc:utahleague", "utahmtb.org", "Utah League", OrganizationKind.LEAGUE, VouchRelation.MEMBER),
            vouch("did:plc:lonepeak", "lonepeakmtb.org", "Lone Peak Composite", OrganizationKind.TEAM, VouchRelation.TEAM),
            vouch("did:plc:pcc", "pcmtb.org", "Park City Composite", OrganizationKind.TEAM, VouchRelation.TEAM, VouchStatus.RENAMED),
        )

    private fun found(did: String, handle: String, name: String, reason: String? = null) =
        Vouchable(
            organization = OrganizationView(did = Did(did), handle = Handle(handle), kind = OrganizationKind.TEAM, displayName = name),
            isClub = true,
            allowed = reason == null,
            name = name,
            reason = reason,
        )

    val all: Map<String, VerifiedOrganizationsState>
        get() = pagedSamples<OwnVouch, VouchScope?, VerifiedOrganizationsState>(vouches, scope) { VerifiedOrganizationsState(vouches = it) }

    /**
     * Beyond [all]: a search with an out-of-scope match, a failed search, the confirm sheet as a root, asking to revoke, and a club whose
     * session here can't write its vouches.
     */
    val variants: Map<String, VerifiedOrganizationsState>
        get() {
            val loaded = PagedStates.end<OwnVouch, VouchScope?>(vouches, scope)
            val results =
                PagedStates.loaded(
                    listOf(
                        found("did:plc:draper", "drapermtb.org", "Draper Composite"),
                        found("did:plc:boise", "boisemtb.org", "Boise Composite", VouchRefusal.OUTSIDE_REGION),
                    ),
                )
            val draft =
                VouchDraft(
                    subject = "did:plc:draper",
                    handle = "drapermtb.org",
                    name = "Draper Composite",
                    kind = OrganizationKind.TEAM,
                    isClub = true,
                    relation = VouchRelation.TEAM,
                    delegateKinds = kotlinx.collections.immutable.persistentListOf(OrganizationKind.TEAM),
                )
            return mapOf(
                "searching" to VerifiedOrganizationsState(vouches = loaded, query = textFieldStateOf("composite"), results = results),
                "searchFailed" to
                    VerifiedOrganizationsState(vouches = loaded, query = textFieldStateOf("composite"), results = PagedStates.failed()),
                "confirming" to VerifiedOrganizationsState(vouches = loaded, draft = draft),
                "revoking" to VerifiedOrganizationsState(vouches = loaded, revoking = vouches[1]),
                "clubSignIn" to VerifiedOrganizationsState(vouches = loaded, canWrite = false, needsClubSignIn = true),
            )
        }
}
