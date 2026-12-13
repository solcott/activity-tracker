package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** A members tab's headings (clubs/delegated-verification): one per relation where it starts, and none in a tab of one relation. */
class VouchTextsTest {
    private fun member(did: String, relation: String) =
        VouchedOrganization(
            OrganizationView(Did(did), handle = Handle("$did.test"), kind = OrganizationKind.TEAM),
            relation = relation,
            isClub = true,
        )

    private fun members(vararg relations: String): PagedState<VouchedOrganization, Unit> =
        pagedStateOf(
            Outcome.Data(Page(relations.mapIndexed { i, relation -> member("did:plc:m$i", relation) }, Unit, null), Origin.Network),
        ) {
            it.organization.did
        }

    @Test
    fun aMixedTabHeadsEachRelationWhereItStarts() {
        val mixed = members(VouchRelation.CHAPTER, VouchRelation.TEAM, VouchRelation.TEAM)
        assertEquals(
            listOf(VouchTexts.groupHeading(VouchRelation.CHAPTER), VouchTexts.groupHeading(VouchRelation.TEAM), null),
            (0..2).map { VouchTexts.memberHeading(mixed.items, it) },
        )
    }

    @Test
    fun aTabOfOneRelationHasNoHeadings() {
        val teams = members(VouchRelation.TEAM, VouchRelation.TEAM)
        assertEquals(listOf(null, null), (0..1).map { VouchTexts.memberHeading(teams.items, it) })
    }
}
