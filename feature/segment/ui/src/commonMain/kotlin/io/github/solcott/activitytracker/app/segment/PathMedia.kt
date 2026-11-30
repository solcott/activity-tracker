package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.string

/**
 * The trail's official photo (segments/path-media), across the header at 16:9 cropped from the centre, opening the trail's photos on a tap;
 * its credit line under it when the description's doesn't credit it.
 */
@Composable
internal fun OfficialPhoto(state: PathState, modifier: Modifier = Modifier) {
    val photo = state.photo ?: return
    val label = state.photoLabel?.string().orEmpty()
    // A photo that fails to load leaves only its credit, never an empty box.
    var failed by remember(photo.image.fullsize) { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!failed)
            AsyncImage(
                photo.image.fullsize,
                contentDescription = null,
                modifier =
                    Modifier.fillMaxWidth()
                        .aspectRatio(SHAPE)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(role = Role.Button) { state.eventSink(PathEvent.OpenOfficialPhoto) }
                        .semantics { contentDescription = label }
                        .handCursor()
                        .testTag(OFFICIAL_PHOTO_TAG),
                contentScale = ContentScale.Crop,
                onError = { failed = true },
            )
        state.photoCredit?.let { MediaCreditLine(it) }
    }
}

/**
 * The trail's official description (segments/path-media): its paragraphs folded to [FOLDED_LINES] lines, with More when they run past them
 * and Less once shown whole; then its credit line.
 */
@Composable
internal fun OfficialDescription(state: PathState, modifier: Modifier = Modifier) {
    val paragraphs = state.paragraphs
    if (paragraphs.isEmpty()) return
    val expanded = state.descriptionExpanded
    // Whether the folded text ran past its lines, measured as it's laid out; once shown whole the control stays to fold it again.
    var overflows by remember(paragraphs) { mutableStateOf(false) }
    Column(modifier.testTag(OFFICIAL_DESCRIPTION_TAG), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (expanded) {
            // Whole: each paragraph its own text, PARAGRAPH_GAP apart.
            Column(verticalArrangement = Arrangement.spacedBy(PARAGRAPH_GAP)) {
                paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        } else {
            // Folded: the paragraphs on consecutive lines, so the fold never spends a line on a gap or ends at one.
            Text(
                paragraphs.joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = FOLDED_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { overflows = it.hasVisualOverflow },
            )
        }
        if (expanded || overflows) {
            val label = PathMediaTexts.toggleLabel(expanded).string()
            AppTextButton(
                onClick = { state.eventSink(PathEvent.ToggleDescription) },
                Modifier.semantics { contentDescription = label }.testTag(DESCRIPTION_TOGGLE_TAG),
            ) {
                Text(PathMediaTexts.toggle(expanded).string())
            }
        }
        state.descriptionCredit?.let { MediaCreditLine(it) }
    }
}

/** A media credit's line, muted, its licence's name a link to its deed when it has one. */
@Composable
internal fun MediaCreditLine(credit: MediaCredit, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, link: Color? = null) {
    val line = credit.line.string()
    val linkColor = link ?: MaterialTheme.colorScheme.primary
    val text =
        remember(line, credit, linkColor) {
            buildAnnotatedString {
                val at = line.lastIndexOf(credit.license)
                val url = credit.url
                if (url == null || at < 0) {
                    append(line)
                } else {
                    append(line.substring(0, at))
                    withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = linkColor)))) { append(credit.license) }
                    append(line.substring(at + credit.license.length))
                }
            }
        }
    BasicText(text, style = MaterialTheme.typography.bodySmall.merge(TextStyle(color = color)))
}

/**
 * The photo's shape on the page: 16:9, cropped from the centre, so on a phone's sheet the trail's line still shows under it; the viewer
 * shows it whole.
 */
private const val SHAPE = 16f / 9f

/** The space between the description's paragraphs shown whole. */
private val PARAGRAPH_GAP = 8.dp

/** How many lines the description shows folded. */
private const val FOLDED_LINES = 4

internal const val OFFICIAL_PHOTO_TAG = "official-photo"
internal const val OFFICIAL_DESCRIPTION_TAG = "official-description"
internal const val DESCRIPTION_TOGGLE_TAG = "description-toggle"
