package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.errorText
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList

// Pieces the Create segment and Create dive site screens share.

/**
 * [heading] (that what's drawn matches places already there) over a button for each of [labels], opening that place ([onOpen], by index).
 */
@Composable
fun PlaceDuplicates(heading: String, labels: ImmutableList<String>, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(heading, style = MaterialTheme.typography.bodyMedium)
        labels.forEachIndexed { index, label -> AppTextButton(onClick = { onOpen(index) }) { Text(label) } }
    }
}

/** Why a create screen can't offer its form, filling the screen. */
@Composable
fun CreatePlaceMessage(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A create form's notices, above its strips and never inside one (DESIGN.md "Save bar"): the places already there to open ([duplicates]
 * under [duplicatesHeading]), that today's allowance is used ([limitText]), each on the info banner, and a failed check or publish
 * ([error]) on the error banner. Nothing while there is none.
 */
@Composable
fun CreatePlaceNotices(
    duplicatesHeading: String,
    duplicates: ImmutableList<String>,
    onOpenDuplicate: (Int) -> Unit,
    limitText: String?,
    error: UiError?,
    modifier: Modifier = Modifier,
) {
    if (duplicates.isEmpty() && limitText == null && error == null) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (duplicates.isNotEmpty()) {
            AppBanner(AppBannerTone.Info) { PlaceDuplicates(duplicatesHeading, duplicates, onOpenDuplicate) }
        }
        limitText?.let { AppBanner(AppBannerTone.Info) { Text(it) } }
        error?.let { AppBanner(AppBannerTone.Error) { Text(errorText(it)) } }
    }
}

/** A create form's map card: [map] across the card, then anything [under] it (a segment's figures). */
@Composable
fun CreatePlaceMapCard(modifier: Modifier = Modifier, under: (@Composable () -> Unit)? = null, map: @Composable () -> Unit) {
    AppCard(modifier) {
        Column {
            map()
            under?.invoke()
        }
    }
}

/**
 * A create form's publish bar (DESIGN.md "Save bar"): [title] over [line], what publishing makes public or why it can't, and Publish
 * ("Publishing…" and busy while [publishing]).
 */
@Composable
fun CreatePlacePublishBar(title: String, line: String, publishing: Boolean, enabled: Boolean, inPane: Boolean, onPublish: () -> Unit) {
    AppSaveBar(
        title = title,
        line = line,
        saveLabel = CreatePlaceTexts.publish(publishing).string(),
        onSave = onPublish,
        enabled = enabled,
        inPane = inPane,
        busy = publishing,
    )
}

/**
 * A create form's Name strip: [title] over the name as typed, or "Not named yet", opening [name]'s field labelled [fieldLabel]. [modifier]
 * reaches the strip's row (a test tag).
 */
@Composable
@Suppress("LongParameterList") // The strip's text, its field, and its toggle.
fun CreatePlaceNameStrip(
    title: String,
    name: TextFieldState,
    fieldLabel: String,
    isOpen: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    AppSummaryStrip(
        title = title,
        summary = CreatePlaceTexts.nameSummary(name.text.toString()).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        rowModifier = modifier,
    ) {
        AppTextField(
            name,
            label = fieldLabel,
            enabled = enabled,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * A create form's Who sees it strip: [summary] under its title, opening [note], what publishing makes public, muted. [modifier] reaches the
 * strip's row.
 */
@Composable
fun CreatePlaceVisibilityStrip(summary: String, note: String, isOpen: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    AppSummaryStrip(
        title = CreatePlaceTexts.visibilityTitle.string(),
        summary = summary,
        isOpen = isOpen,
        onToggle = onToggle,
        rowModifier = modifier,
    ) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
