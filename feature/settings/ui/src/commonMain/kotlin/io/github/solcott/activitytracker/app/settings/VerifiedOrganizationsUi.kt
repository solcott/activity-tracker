package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubSignInNote
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.quietLink
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.handleLabel
import io.github.solcott.activitytracker.app.ui.lazyCardRow
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Verified organizations (clubs/delegated-verification): what the scope covers, the search with each match allowed or dimmed with why,
 * then, with nothing typed, the organizations verified, a stale one flagged with Verify again under its flag where that mends it, each with
 * Revoke under More. Picking a match or Verify again opens the confirm sheet; Revoke asks first. iOS draws the same as
 * `VerifiedOrganizationsView`.
 */
@CircuitInject(VerifiedOrganizationsScreen::class, SessionScope::class)
@Composable
fun VerifiedOrganizationsUi(state: VerifiedOrganizationsState, modifier: Modifier = Modifier) {
    val searching = state.searching
    ListScreen(
        title = state.title.string(),
        onBack = { state.eventSink(VerifiedOrganizationsEvent.Back) },
        modifier = modifier,
        canLoadMore = !searching && state.vouches.canLoadMore,
        onLoadMore = { state.eventSink(VerifiedOrganizationsEvent.LoadMore) },
    ) {
        // The scope and search lead the list in its own inset, as its cards do, so they line up at any width.
        item(key = "search") {
            Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.scopeLine?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state.needsClubSignIn) {
                    ClubSignInNote(
                        state.signingIn,
                        { state.eventSink(VerifiedOrganizationsEvent.SignInAsClub) },
                        contentPadding = PaddingValues(0.dp),
                    )
                }
                if (state.offersSearch) {
                    SearchField(state.query, state.searchLabel.string(), Modifier.fillMaxWidth())
                }
                state.error?.let { ErrorText(it) }
            }
        }
        if (searching) results(state) else vouches(state)
    }
    state.draft?.let { ConfirmSheet(it, state) }
    if (state.revoking != null) {
        AppAlertDialog(
            VouchTexts.revokeTitle.string(),
            state.revokeBody?.string().orEmpty(),
            persistentListOf(
                AppDialogAction(VouchTexts.revoke.string(), destructive = true) {
                    state.eventSink(VerifiedOrganizationsEvent.Revoke)
                },
            ),
            VouchTexts.cancel.string(),
            onDismiss = { state.eventSink(VerifiedOrganizationsEvent.CancelRevoke) },
        )
    }
}

/** The matches for what's typed: none while the search failed, whose failure shows with Try again. */
private fun LazyListScope.results(state: VerifiedOrganizationsState) {
    val retry = { state.eventSink(VerifiedOrganizationsEvent.RetrySearch) }
    pagedRefreshStatus(state.results, UiError.Kind.SearchVouchable, retry)
    val shown = state.shownResults
    itemsIndexed(shown, key = { _, found -> "found:${found.organization.did.value}" }) { index, found ->
        Box(Modifier.lazyCardRow(first = index == 0, last = index == shown.lastIndex, side = 0.dp)) { ResultRow(found, state) }
    }
    pagedFooter(state.results, UiError.Kind.SearchVouchable, retry) {
        Text(
            VouchTexts.searchEmpty.string(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultRow(found: Vouchable, state: VerifiedOrganizationsState) {
    val org = found.organization
    val name = LabelText.name(state.nameOf(found)).string()
    val reason = state.reason(found)
    AppItemRow(
        title = { Text(name, style = MaterialTheme.typography.bodyLarge) },
        modifier = if (reason != null) Modifier.alpha(DIMMED) else Modifier,
        onClick = if (reason == null) ({ state.eventSink(VerifiedOrganizationsEvent.Pick(found)) }) else null,
        leading = { ClubAvatar(org.did.value, name, org.avatar, AVATAR) },
    ) {
        Text(
            (reason ?: VouchTexts.memberLine(org)).string(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "You verify", then each vouch with its flag and actions, paged. */
private fun LazyListScope.vouches(state: VerifiedOrganizationsState) {
    val retry = { state.eventSink(VerifiedOrganizationsEvent.Retry) }
    pagedRefreshStatus(state.vouches, UiError.Kind.LoadVouches, retry)
    if (state.vouches.items.isNotEmpty()) {
        item(key = "list-title") { AppSectionHeader(VouchTexts.listTitle.string()) }
    }
    val vouches = state.vouches.items
    itemsIndexed(vouches, key = { _, vouch -> "vouch:${vouch.subject.value}" }) { index, vouch ->
        Box(Modifier.lazyCardRow(first = index == 0, last = index == vouches.lastIndex, side = 0.dp)) { VouchRow(vouch, state) }
    }
    pagedFooter(state.vouches, UiError.Kind.LoadVouches, retry) {
        Text(VouchTexts.listEmpty.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VouchRow(vouch: OwnVouch, state: VerifiedOrganizationsState) {
    val name = LabelText.name(state.nameOf(vouch)).string()
    AppItemRow(
        title = { Text(name, style = MaterialTheme.typography.bodyLarge) },
        onClick = { state.eventSink(VerifiedOrganizationsEvent.Open(vouch.subject.value, vouch.isClub)) },
        leading = { ClubAvatar(vouch.subject.value, name, vouch.avatar, AVATAR) },
        trailing = {
            // Revoke under More, so a flagged name keeps its width; Verify again is on the stale row itself, under its flag.
            val revoke = VouchTexts.revoke.string()
            AppMoreMenu(
                VouchTexts.more(name).string(),
                persistentListOf(
                    AppMenuItem(revoke, destructive = true) { state.eventSink(VerifiedOrganizationsEvent.AskRevoke(vouch)) },
                ),
                enabled = state.canAct,
            )
        },
    ) {
        Text(state.rowLine(vouch).string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.flag(vouch)?.let {
            // A stale vouch is a state, not a failure: ink, as D2's paused chip (DESIGN.md "Status Is Ink").
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        if (state.canVerifyAgain(vouch)) {
            // A quiet link under the flag, its highlight bleeding past the text so it lines up with the lines above.
            Text(
                VouchTexts.verifyAgain.string(),
                Modifier.then(
                    if (!state.canAct) Modifier else Modifier.quietLink { state.eventSink(VerifiedOrganizationsEvent.VerifyAgain(vouch)) },
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (state.canAct) 1f else DIMMED),
            )
        }
    }
}

/**
 * The confirm sheet: the name, handle and kind as they'll be written, the relation, and for a root the kinds the organization may verify in
 * turn, under a note that the vouch is public.
 */
@Composable
private fun ConfirmSheet(draft: VouchDraft, state: VerifiedOrganizationsState) {
    AppBottomSheet(onDismiss = { state.eventSink(VerifiedOrganizationsEvent.CancelDraft) }, sheetState = rememberAppSheetState()) {
        // The header pads itself, so it sits outside the body's column and their text lines up at 24dp.
        AppSheetHeader(
            draft.title.string(),
            VouchTexts.cancel.string(),
            onCancel = { state.eventSink(VerifiedOrganizationsEvent.CancelDraft) },
            confirmLabel = VouchTexts.confirm.string(),
            onConfirm = { state.eventSink(VerifiedOrganizationsEvent.Confirm) },
            confirmEnabled = state.canConfirm,
        )
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                VouchTexts.confirmNote.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Fact(VouchTexts.confirmName, draft.name)
            Fact(VouchTexts.confirmHandle, handleLabel(draft.handle))
            Fact(VouchTexts.confirmKind, draft.kindText.string())
            Text(VouchTexts.confirmRelation.string(), style = MaterialTheme.typography.titleSmall)
            val relations = draft.relations
            AppSegmentedControl(
                relations.map { draft.relationText(it).string() }.toImmutableList(),
                selected = relations.indexOf(draft.relation).coerceAtLeast(0),
                onSelect = { state.eventSink(VerifiedOrganizationsEvent.SetRelation(relations[it])) },
                modifier = Modifier.fillMaxWidth(),
            )
            draft.delegateKinds.forEach { kind ->
                val on = draft.mayVouches(kind)
                // A row of the body's column, its highlight bleeding past the text so the label lines up with the facts above.
                AppListRow(
                    title = draft.mayVerifyText(kind).string(),
                    onClick = { state.eventSink(VerifiedOrganizationsEvent.SetMayVouch(kind, !on)) },
                    placement = HighlightPlacement.Bleed,
                    trailing = { AppCheckbox(on, onCheckedChange = null) },
                )
            }
        }
    }
}

@Composable
private fun Fact(label: AppText, value: String) {
    Column {
        Text(label.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private val AVATAR = 40.dp
private const val DIMMED = 0.6f
