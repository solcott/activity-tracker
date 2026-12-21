package io.github.solcott.activitytracker.app.login

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppFieldMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList

/**
 * The suggestions in the promises' place on a phone (auth/handle-typeahead, design D7): one card, its bottom edge on the field, of this
 * device's accounts, then the AppView's and Bluesky's matches under their headings, the Bluesky offer and a line for what's still coming.
 */
@Composable
internal fun HandleSuggestionsCard(suggestions: HandleSuggestions, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            HandleSuggestionsList(suggestions, highlighted = null, placement = HighlightPlacement.Gutter)
        }
    }
}

/**
 * A phone's sign-in while the suggestions show: their card on the field, taking the height it needs first and scrolling its rows when
 * that's more than there is, so the keyboard never pushes the card's foot off the field, and the header above it only when all of it fits.
 */
@Composable
internal fun SuggestionsOverField(state: LoginState, modifier: Modifier = Modifier) {
    Layout(
        content = {
            LoginHeader(compact = true)
            HandleSuggestionsCard(state.suggestions)
        },
        modifier = modifier.fillMaxWidth().padding(bottom = 16.dp),
    ) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0)
        val card = measurables[1].measure(loose)
        val header = measurables[0].measure(loose.copy(maxHeight = Constraints.Infinity))
        val headerFits = header.height + HEADER_GAP.roundToPx() + card.height <= constraints.maxHeight
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (headerFits) header.place(0, 0)
            card.place(0, constraints.maxHeight - card.height)
        }
    }
}

/** Between the header and the suggestions' card under it. */
private val HEADER_GAP = 16.dp

/**
 * The suggestions' groups, the offer and the status line, for the phone's card and the desktop and web menu alike. [highlighted] is the row
 * the arrow keys are on, as an index into [HandleSuggestions.rows].
 */
@Composable
internal fun HandleSuggestionsList(suggestions: HandleSuggestions, highlighted: Int?, placement: HighlightPlacement) {
    val send = suggestions.eventSink
    val appViewStart = suggestions.device.size
    val blueskyStart = appViewStart + suggestions.appView.size
    SuggestionGroup(HandleSuggestionTexts.device.string(), suggestions.device, 0, highlighted, placement, send)
    SuggestionGroup(
        HandleSuggestionTexts.appView.string().takeIf { suggestions.device.isNotEmpty() },
        suggestions.appView,
        appViewStart,
        highlighted,
        placement,
        send,
    )
    SuggestionGroup(HandleSuggestionTexts.bluesky.string(), suggestions.bluesky, blueskyStart, highlighted, placement, send)
    HandleSuggestionTexts.status(suggestions.status)?.let { line ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (suggestions.status == SuggestionStatus.Loading) AppProgressIndicator(Modifier.size(16.dp))
            Text(line.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    BlueskyOfferRow(suggestions.offer, send)
}

/** One group's heading, when it has one, over its rows; [start] is its first row's index in [HandleSuggestions.rows]. */
@Composable
private fun SuggestionGroup(
    title: String?,
    rows: ImmutableList<HandleSuggestion>,
    start: Int,
    highlighted: Int?,
    placement: HighlightPlacement,
    send: (HandleSuggestionsEvent) -> Unit,
) {
    if (rows.isEmpty()) return
    title?.let { SuggestionsHeading(it) }
    rows.forEachIndexed { i, row ->
        HandleSuggestionRow(
            row,
            onPick = { send(HandleSuggestionsEvent.Pick(row.handle)) },
            onForget = { send(HandleSuggestionsEvent.Forget(row.did)) },
            highlighted = highlighted == start + i,
            placement = placement,
        )
    }
}

/** A heading over one group of rows, inside the card or menu. */
@Composable
private fun SuggestionsHeading(title: String) {
    Text(
        title,
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * One suggested account: its picture, its name in semibold over its handle, and on this device's rows a × that forgets it. A tap picks it,
 * filling the field and signing in.
 */
@Composable
internal fun HandleSuggestionRow(
    row: HandleSuggestion,
    onPick: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    placement: HighlightPlacement = HighlightPlacement.Fill,
) {
    Row(
        modifier
            .fillMaxWidth()
            .highlight(selected = highlighted, placement = placement)
            .clickable(role = Role.Button, onClick = onPick)
            .highlightInset(placement = placement),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(row.avatarUrl, row.title, 40.dp)
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.title != row.handle) {
                Text(
                    row.handle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (row.forgettable) AppIconButton(AppIcon.Close, HandleSuggestionTexts.forget(row).string(), onClick = onForget)
    }
}

/** The list's last row: the offer to search Bluesky, its explanation with Search Bluesky and Not now, or the search on with Turn off. */
@Composable
private fun BlueskyOfferRow(offer: BlueskyOffer, send: (HandleSuggestionsEvent) -> Unit) {
    when (offer) {
        BlueskyOffer.None -> Unit
        BlueskyOffer.Offer ->
            AppTextButton(onClick = { send(HandleSuggestionsEvent.OfferBluesky) }, Modifier.padding(horizontal = 4.dp)) {
                Text(HandleSuggestionTexts.offer.string())
            }
        BlueskyOffer.Explaining ->
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(HandleSuggestionTexts.offerExplain.string(), style = MaterialTheme.typography.bodyMedium)
                // Each button keeps its label on one line; in a narrow menu Not now drops under Search Bluesky rather than wrap.
                FlexBox(
                    config = {
                        wrap(FlexWrap.Wrap)
                        alignItems(FlexAlignItems.Center)
                        columnGap(8.dp)
                    },
                ) {
                    AppSecondaryButton(onClick = { send(HandleSuggestionsEvent.SearchBluesky) }) {
                        Text(HandleSuggestionTexts.searchBluesky.string(), maxLines = 1, softWrap = false)
                    }
                    AppTextButton(onClick = { send(HandleSuggestionsEvent.NotNow) }) {
                        Text(HandleSuggestionTexts.notNow.string(), maxLines = 1, softWrap = false)
                    }
                }
            }
        BlueskyOffer.On ->
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    HandleSuggestionTexts.blueskyOn.string(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppTextButton(onClick = { send(HandleSuggestionsEvent.TurnOffBluesky) }) { Text(HandleSuggestionTexts.turnOff.string()) }
            }
    }
}

/**
 * Desktop and web's suggestions, in a menu under the field that leaves the field the keyboard. The handle check's failure leads it while
 * it's open, since the menu would cover that line under the field.
 */
@Composable
internal fun BoxScope.HandleSuggestionsMenu(
    state: LoginState,
    expanded: Boolean,
    highlighted: Int?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppFieldMenu(expanded = expanded, onDismiss = onDismiss, modifier = modifier) {
        HandleMissingText(shown = state.handleMissing, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        HandleSuggestionsList(state.suggestions, highlighted, HighlightPlacement.Gutter)
    }
}

/** "No account found for that handle", from the check as typing paused (design D6), while [shown]. */
@Composable
internal fun HandleMissingText(shown: Boolean, modifier: Modifier = Modifier) {
    if (!shown) return
    Text(
        HandleSuggestionTexts.handleMissing.string(),
        modifier,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}
