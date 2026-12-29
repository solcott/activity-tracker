package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTintedRow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * What every request and invite is answered on (DESIGN.md "Inbox"; the Inbox's and Manage club's join requests), on the page: who asks
 * ([lead], a person's or a club's row), what they ask ([asks], then the [message] they wrote and a [detail] line), then [declineLabel]
 * outlined (left out when [onDecline] is null: a session that can't decline) and [primary] filled (left out when null), both held while
 * [enabled] is false. It reads in that order: who, what, then the answers.
 */
@Composable
@Suppress("LongParameterList") // Who asks, what they ask, and the card's two actions.
fun DecisionCard(
    lead: @Composable () -> Unit,
    asks: String,
    enabled: Boolean,
    declineLabel: String,
    onDecline: (() -> Unit)?,
    primary: String?,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    message: String? = null,
    /** A hairline over it, for every one but the first of a run. */
    divider: Boolean = false,
) {
    AppGroup(modifier, top = 0.dp, inset = 0.dp) {
        if (divider) AppStripDivider()
        Column(Modifier.padding(bottom = 16.dp)) {
            lead()
            Text(asks, style = MaterialTheme.typography.bodyLarge)
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onDecline?.let { AppSecondaryButton(onClick = it, enabled = enabled) { Text(declineLabel) } }
                primary?.let { AppButton(onClick = onPrimary, enabled = enabled) { Text(it) } }
            }
        }
    }
}

/**
 * The count of what's waiting, leading a page of decisions (DESIGN.md "Decisions lead"; the Inbox, Manage club's requests): the [number] at
 * title size, then its [label] in body, on a quiet lilac (a low-chroma tint of the primary, so a card's filled action stays the loudest
 * violet), read aloud as one phrase ([spoken]). With no [number], the label alone ("Nothing waiting"). An [action] (the reports banner's
 * Review) sits at its trailing end.
 */
@Composable
fun WaitingBanner(
    number: String?,
    label: String,
    spoken: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    WaitingBanner(persistentListOf(WaitingFigure(number, label)), spoken, modifier, action)
}

/** One count of a [WaitingBanner]: the [number] at title size, then its [label]; the label alone with no number. */
@Immutable data class WaitingFigure(val number: String?, val label: String)

/** A [WaitingBanner] of several [figures] ("3 waiting", "2 new"), side by side while they fit, read aloud as one phrase ([spoken]). */
@Composable
fun WaitingBanner(
    figures: ImmutableList<WaitingFigure>,
    spoken: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    AppTintedRow(modifier = modifier, verticalAlignment = if (action != null) Alignment.CenterVertically else Alignment.Top) {
        FlowRow(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            figures.forEach { figure ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    figure.number?.let { number ->
                        Text(
                            number,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    Text(figure.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.alignByBaseline())
                }
            }
        }
        action?.invoke()
    }
}
