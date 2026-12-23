package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.app.text.VerificationTexts
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * Verified organizations (clubs/delegated-verification): the organizations this account, or the club [club] it owns, verifies through its
 * trusted verifier's scope. It says what the scope covers, searches organizations to verify (each out-of-scope one with its reason), lists
 * its vouches with stale ones flagged and Verify again where a change can be confirmed, and revokes after asking. A vouch is the public
 * `actor.vouch` record, written as the account through the outbox or as the club.
 */
@CircuitSerializable(SessionScope::class) data class VerifiedOrganizationsScreen(val club: String? = null) : SettingsPage

/**
 * The confirm sheet for verifying [subject] (new, or again after it changed): its name, handle and kind as they will be written, the
 * [relation] (picked from [VouchTexts.relations], defaulting by kind), and, for a root whose trust allows one level, the kinds it may
 * verify in turn ([mayVouch] out of [delegateKinds]).
 */
@Immutable
data class VouchDraft(
    val subject: String,
    val handle: String,
    val name: String,
    val kind: String,
    val isClub: Boolean,
    val relation: String,
    /** The kinds the root may let it verify; empty when the scope offers no delegation. */
    val delegateKinds: ImmutableList<String> = persistentListOf(),
    val mayVouch: ImmutableSet<String> = persistentSetOf(),
) {
    val title: AppText
        get() = VouchTexts.confirmTitle(name)

    val kindText: AppText
        get() = OrganizationTexts.kind(kind)

    /** Whether the sheet offers delegation. */
    val offersDelegation: Boolean
        get() = delegateKinds.isNotEmpty()

    fun relationText(relation: String): AppText = VerificationTexts.relation(relation)

    fun mayVerifyText(kind: String): AppText = VouchTexts.mayVerify(kind)

    /** Whether the organization may verify [kind] in turn: its box is ticked. */
    fun mayVouches(kind: String): Boolean = kind in mayVouch

    /** The relations the sheet offers, in order. */
    val relations: ImmutableList<String>
        get() = VouchTexts.relations.toImmutableList()

    companion object {
        /** A draft for one search result, its relation defaulting by kind. */
        fun of(found: Vouchable, scope: VouchScope?, own: Boolean): VouchDraft {
            val org = found.organization
            return VouchDraft(
                subject = org.did.value,
                handle = org.handle.value,
                name = found.name ?: org.displayName ?: org.handle.value,
                kind = org.kind,
                isClub = found.isClub,
                relation = VouchTexts.defaultRelation(org.kind),
                delegateKinds = delegatesOf(scope, own),
            )
        }

        /** A draft to verify [vouch]'s organization again as it is now, keeping the relation and delegation. */
        fun again(vouch: OwnVouch, scope: VouchScope?, own: Boolean): VouchDraft =
            VouchDraft(
                subject = vouch.subject.value,
                handle = vouch.handle.value,
                name = vouch.displayName ?: vouch.handle.value,
                kind = vouch.kind,
                isClub = vouch.isClub,
                relation = vouch.relation,
                delegateKinds = delegatesOf(scope, own),
                mayVouch = vouch.mayVouch.orEmpty().filter { it in delegatesOf(scope, own) }.toImmutableSet(),
            )

        private fun delegatesOf(scope: VouchScope?, own: Boolean): ImmutableList<String> =
            scope?.delegateKinds?.takeIf { own }.orEmpty().toImmutableList()
    }
}

@Immutable
data class VerifiedOrganizationsState(
    /** This account's or club's vouches, newest first, with the scope they're judged by as the page's meta (ui/content-loading). */
    val vouches: PagedState<OwnVouch, VouchScope?> = pagedStateOf(),
    /** The search box; results come a moment after typing stops. */
    val query: TextFieldState = textFieldStateOf(),
    /** Organizations matching [query], each allowed or with why not. A failed search shows nothing, with the error. */
    val results: PagedState<Vouchable, Unit> = pagedStateOf(),
    /** The confirm sheet, or null. */
    val draft: VouchDraft? = null,
    /** The vouch whose Revoke is being confirmed, or null. */
    val revoking: OwnVouch? = null,
    /** Whether a vouch or revoke is being written. */
    val saving: Boolean = false,
    /** Why the last vouch, revoke or search failed. */
    val error: UiError? = null,
    /** Whether vouches can be written: always as the account, and as a club once its session here is known to cover them. */
    val canWrite: Boolean = true,
    /** Whether the page offers Sign in as the club: this device has no session as it, or one from before the app asked for vouches. */
    val needsClubSignIn: Boolean = false,
    /** Whether that sign-in is under way. */
    val signingIn: Boolean = false,
    val eventSink: (VerifiedOrganizationsEvent) -> Unit = {},
) : CircuitUiState {
    /** The scope the vouches are judged by: null until loaded, and for an account no trust lets vouch. */
    val scope: VouchScope?
        get() = vouches.meta

    /** Whether the account is its scope's root, rather than verifying through a root's vouch. */
    val own: Boolean
        get() = scope?.delegateKinds != null

    /** "You can verify leagues and teams in Utah", or as a delegate "NICA lets you verify teams in Utah"; null until loaded. */
    val scopeLine: AppText?
        get() = scope?.let { VouchTexts.scope(it, own) }

    val title: AppText
        get() = VouchTexts.title

    val searchLabel: AppText
        get() = VouchTexts.searchLabel

    /** Whether the search is offered: there is a scope to judge matches by, and a match can be verified. */
    val offersSearch: Boolean
        get() = scope != null && canWrite

    /** What the list says while it is empty. */
    val listEmpty: AppText
        get() = VouchTexts.listEmpty(offersSearch)

    /** Whether a vouch's Verify again and Revoke can be used. */
    val canAct: Boolean
        get() = canWrite && !saving

    /** Whether something is typed: the results show in the list's place. */
    val searching: Boolean
        get() = query.text.isNotBlank()

    /** Whether the last search failed; its failure shows in the results' place. */
    val searchFailed: Boolean
        get() = results.refresh is LoadStatus.Failed

    /** The results to list: none while the search failed (its failure shows instead), never the last search's. */
    val shownResults: ImmutableList<Vouchable>
        get() = if (searchFailed || query.text.isBlank()) persistentListOf() else results.items.toImmutableList()

    /** Whether the search found nothing for what's typed, once it answered. */
    val searchedEmpty: Boolean
        get() = query.text.isNotBlank() && results.hasLoaded && results.items.isEmpty() && !searchFailed

    fun reason(found: Vouchable): AppText? = if (found.allowed) null else VouchTexts.reason(found.reason)

    fun rowLine(vouch: OwnVouch): AppText = VouchTexts.rowLine(vouch)

    fun flag(vouch: OwnVouch): AppText? = VouchTexts.flag(vouch)

    fun canVerifyAgain(vouch: OwnVouch): Boolean = VouchTexts.canVerifyAgain(vouch)

    fun nameOf(vouch: OwnVouch): String = vouch.displayName ?: vouch.handle.value

    fun nameOf(found: Vouchable): String = found.name ?: found.organization.displayName ?: found.organization.handle.value

    /** The revoke confirmation's body, naming [revoking]. */
    val revokeBody: AppText?
        get() = revoking?.let { VouchTexts.revokeBody(nameOf(it)) }

    /** The confirm sheet's button can be pressed: a draft, nothing being written. */
    val canConfirm: Boolean
        get() = draft != null && !saving
}

sealed interface VerifiedOrganizationsEvent {
    data object Back : VerifiedOrganizationsEvent

    data object LoadMore : VerifiedOrganizationsEvent

    data object Retry : VerifiedOrganizationsEvent

    data object RetrySearch : VerifiedOrganizationsEvent

    /** Opens the confirm sheet for an allowed search result. */
    data class Pick(val found: Vouchable) : VerifiedOrganizationsEvent

    /** Opens the confirm sheet to verify a stale vouch's organization again as it is now. */
    data class VerifyAgain(val vouch: OwnVouch) : VerifiedOrganizationsEvent

    data class SetRelation(val relation: String) : VerifiedOrganizationsEvent

    data class SetMayVouch(val kind: String, val on: Boolean) : VerifiedOrganizationsEvent

    data object Confirm : VerifiedOrganizationsEvent

    data object CancelDraft : VerifiedOrganizationsEvent

    data class AskRevoke(val vouch: OwnVouch) : VerifiedOrganizationsEvent

    data object Revoke : VerifiedOrganizationsEvent

    data object CancelRevoke : VerifiedOrganizationsEvent

    /** Opens a vouched organization's page, a club's when [isClub]. */
    data class Open(val did: String, val isClub: Boolean) : VerifiedOrganizationsEvent

    /** Signs in as the club at its host, so its vouches can be written. */
    data object SignInAsClub : VerifiedOrganizationsEvent

    data object DismissError : VerifiedOrganizationsEvent
}
