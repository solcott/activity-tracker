package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.VouchRefusal
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The words for an organization's vouches (clubs/delegated-verification), which the profile and club pages, Organization settings, Manage
 * club and Verified organizations share and both UIs resolve: the members tab named by relation, the scope line, the search's reasons, a
 * vouch's status flags, Revoke and the confirm sheet. The chip and its sheet's lines are [VerificationTexts]'.
 */
@Suppress("TooManyFunctions") // One per piece of the members tab and Verified organizations, which both UIs ask by name.
object VouchTexts {
    /** "Teams · 48": an organization's members tab, named by its vouches' commonest relation. */
    fun tab(vouched: VouchedCount): AppText = AppText.named("vouch_tab_${relationKey(vouched.relation)}", AppText.whole(vouched.count))

    /** A member's name: its display name, or its handle when it has none. */
    fun memberName(org: OrganizationView): String = org.displayName ?: org.handle.value

    /** "@pcmtb.org · Team": the line under a member's name, and under a search match that can be verified. */
    fun memberLine(org: OrganizationView): AppText = under(org.handle, OrganizationTexts.kind(org.kind))

    /** [handle]'s line with [what] after it, or [what] alone for a handle that doesn't resolve. */
    private fun under(handle: Handle, what: AppText): AppText = LabelText.handleLine(handle.value)?.let { AppText.dotted(it, what) } ?: what

    /** A listed member's name, as [memberName]: also what names the member's type to Swift. */
    fun memberName(member: VouchedOrganization): String = memberName(member.organization)

    /** A listed member's line, as [memberLine]. */
    fun memberLine(member: VouchedOrganization): AppText = memberLine(member.organization)

    /** "Teams": the heading over a relation's organizations in a mixed members tab. */
    fun groupHeading(relation: String): AppText = AppText.named("vouch_group_${relationKey(relation)}")

    /**
     * The heading before the member at [index] in [members] (the tab's loaded items), listed by relation (as `getVouched` orders them): its
     * relation's heading where a new relation starts, and none when every member loaded has the same relation, so a tab of one relation
     * stays a plain list. It takes the items, not the paged state, which Swift export can't carry with its type arguments.
     */
    fun memberHeading(members: List<VouchedOrganization>, index: Int): AppText? {
        val member = members.getOrNull(index)
        val mixed = members.distinctBy { relationKey(it.relation) }.size > 1
        val previous = members.getOrNull(index - 1)
        val starts = previous == null || member != null && relationKey(previous.relation) != relationKey(member.relation)
        return if (member != null && mixed && starts) groupHeading(member.relation) else null
    }

    /** "No organizations verified yet": the members tab with none the viewer may see. */
    val membersEmpty: AppText = AppText.named("vouch_members_empty")

    /** "Verified organizations": the page's title, and its row in Organization settings and Manage club. */
    val title: AppText = AppText.named("vouch_title")

    /** The row's line under its title. */
    val settingsRowHelp: AppText = AppText.named("vouch_settings_row_help")

    /**
     * "NICA lets you verify teams in Utah.", or "You verify leagues and teams." for a root verifier itself ([own]): the page's first line,
     * from [scope].
     */
    fun scope(scope: VouchScope, own: Boolean): AppText {
        val kinds = kindsList(scope.kinds)
        val region = scope.regionName?.let(AppText::written)
        return when {
            own && region != null -> AppText.named("vouch_scope_own_region", kinds, region)
            own -> AppText.named("vouch_scope_own", kinds)
            region != null -> AppText.named("vouch_scope_region", AppText.written(scope.rootName), kinds, region)
            else -> AppText.named("vouch_scope", AppText.written(scope.rootName), kinds)
        }
    }

    /** "teams", "leagues and teams": [kinds] as plural nouns in a sentence. */
    fun kindsList(kinds: List<String>): AppText = AppText.prose(kinds.map(::kindPlural)) ?: kindPlural(OrganizationKind.TRAIL_ORGANIZATION)

    /** "teams": one kind as a plural noun. */
    fun kindPlural(kind: String): AppText =
        AppText.named("vouch_kinds_${kind.takeIf { it in OrganizationKind.all } ?: OrganizationKind.TRAIL_ORGANIZATION}")

    val searchLabel: AppText = AppText.named("vouch_search")
    val searchEmpty: AppText = AppText.named("vouch_search_empty")

    /** Why a result can't be verified, beside it dimmed; an unknown reason reads as "Can't verify". */
    fun reason(reason: String?): AppText =
        AppText.named(if (reason != null && reason in VouchRefusal.all) "vouch_reason_$reason" else "vouch_reason_other")

    /** "You verify": the list's heading. */
    val listTitle: AppText = AppText.named("vouch_list_title")

    /** What an empty list says: it points at the search above only where the page [offersSearch]. */
    fun listEmpty(offersSearch: Boolean): AppText = AppText.named(if (offersSearch) "vouch_list_empty" else "vouch_list_empty_no_search")

    /** "@pcmtb.org · Team": a row's line, its handle and kind now. */
    fun rowLine(vouch: OwnVouch): AppText = under(vouch.handle, VerificationTexts.relation(vouch.relation))

    /** Whether [vouch] no longer shows, so its row says why and offers Verify again where that would help. */
    fun isStale(vouch: OwnVouch): Boolean = vouch.status != VouchStatus.COUNTED

    /** Whether Verify again would make [vouch] count: it stopped matching its subject, which rewriting with the facts now mends. */
    fun canVerifyAgain(vouch: OwnVouch): Boolean =
        vouch.status in setOf(VouchStatus.RENAMED, VouchStatus.HANDLE_CHANGED, VouchStatus.KIND_CHANGED)

    /** "Renamed from Park City Composite · Not shown": a stale row's flag; null for a counted one. */
    fun flag(vouch: OwnVouch): AppText? {
        if (!isStale(vouch)) return null
        val why =
            when (vouch.status) {
                VouchStatus.RENAMED -> AppText.named("vouch_status_renamed", AppText.written(vouch.vouchedName))
                VouchStatus.HANDLE_CHANGED -> AppText.named("vouch_status_handleChanged", AppText.written(vouch.vouchedHandle.value))
                VouchStatus.KIND_CHANGED -> AppText.named("vouch_status_kindChanged", OrganizationTexts.kind(vouch.vouchedKind))
                in VouchStatus.all -> AppText.named("vouch_status_${vouch.status}")
                else -> AppText.named("vouch_status_verifierNotTrusted")
            }
        return AppText.dotted(why, notShown)
    }

    val notShown: AppText = AppText.named("vouch_not_shown")
    val verifyAgain: AppText = AppText.named("vouch_verify_again")

    /** "More for Park City Composite": a row's menu, spoken. */
    fun more(name: String): AppText = AppText.named("vouch_more", AppText.written(name))

    val revoke: AppText = AppText.named("vouch_revoke")
    val revokeTitle: AppText = AppText.named("vouch_revoke_title")

    /** "Park City Composite stops showing that you verify it." */
    fun revokeBody(name: String): AppText = AppText.named("vouch_revoke_body", AppText.written(name))

    /** "Verify Park City Composite": the confirm sheet's title. */
    fun confirmTitle(name: String): AppText = AppText.named("vouch_confirm_title", AppText.written(name))

    val confirmNote: AppText = AppText.named("vouch_confirm_note")
    val confirmName: AppText = AppText.named("vouch_confirm_name")
    val confirmHandle: AppText = AppText.named("vouch_confirm_handle")
    val confirmKind: AppText = AppText.named("vouch_confirm_kind")
    val confirmRelation: AppText = AppText.named("vouch_confirm_relation")

    /** "May verify its own teams": a kind the subject may verify in turn, offered only to a root that may delegate. */
    fun mayVerify(kind: String): AppText = AppText.named("vouch_may_verify", kindPlural(kind))

    val confirm: AppText = AppText.named("vouch_confirm")
    val cancel: AppText = AppText.named("action_cancel")

    /** The relations a vouch may give, in the confirm sheet's order. */
    val relations: ImmutableList<String> =
        persistentListOf(VouchRelation.MEMBER, VouchRelation.CHAPTER, VouchRelation.TEAM, VouchRelation.DISTRICT)

    /** The relation the confirm sheet starts at for a subject of [kind]: a team a Team, a land manager a District, else a Member. */
    fun defaultRelation(kind: String): String =
        when (kind) {
            OrganizationKind.TEAM -> VouchRelation.TEAM
            OrganizationKind.LAND_MANAGER -> VouchRelation.DISTRICT
            else -> VouchRelation.MEMBER
        }

    private fun relationKey(relation: String): String = relation.takeIf { it in VouchRelation.all } ?: VouchRelation.MEMBER
}
