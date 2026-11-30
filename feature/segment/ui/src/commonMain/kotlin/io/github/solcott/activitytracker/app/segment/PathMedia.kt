package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The trail's official photo (segments/path-media), across the header at 16:9 cropped from the centre, opening the trail's photos on a tap;
 * its credit line under it when the description's doesn't credit it.
 */
@Composable
internal fun OfficialPhoto(state: PathState, modifier: Modifier = Modifier) {
    val photo = state.photo ?: return
    OfficialPhotoBlock(photo, state.photoLabel, state.photoCredit, { state.eventSink(PathEvent.OpenOfficialPhoto) }, modifier)
}

/**
 * The trail's official description (segments/path-media): its paragraphs folded to [FOLDED_LINES] lines, with More when they run past them
 * and Less once shown whole; then its credit line.
 */
@Composable
internal fun OfficialDescription(state: PathState, modifier: Modifier = Modifier) {
    OfficialTextBlock(
        state.paragraphs.toImmutableList(),
        state.descriptionExpanded,
        FOLDED_LINES,
        state.descriptionCredit,
        { state.eventSink(PathEvent.ToggleDescription) },
        modifier.testTag(OFFICIAL_DESCRIPTION_TAG),
    )
}

/**
 * An expanded section's official photo and description (segments/path-media), from the trail folded into it, at its rows' [indent]: a small
 * square photo beside the description folded to [SECTION_FOLDED_LINES] lines, then the credits, so the section's rows still show under it
 * on a phone's sheet and the trail's own photo stays the page's one large picture.
 */
@Composable
internal fun SectionMedia(state: PathState, section: PathListItem.Section, indent: Dp, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp + indent, end = 16.dp, top = 4.dp, bottom = 12.dp).testTag(SECTION_MEDIA_TAG),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        section.photo?.let { photo -> OfficialThumbnail(photo, section.photoLabel, { state.eventSink(state.openPhotoEvent(section)) }) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OfficialTextBlock(
                section.paragraphs.toImmutableList(),
                state.isTextExpanded(section),
                SECTION_FOLDED_LINES,
                section.descriptionCredit,
                { state.eventSink(state.toggleTextEvent(section)) },
            )
            section.photoCredit?.let { MediaCreditLine(it) }
        }
    }
}

/** An official [photo] as a [THUMBNAIL] square cropped from the centre, opening the viewer through [onOpen]; nothing once it fails. */
@Composable
private fun OfficialThumbnail(photo: OfficialPhotoView, label: AppText?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val described = label?.string().orEmpty()
    var failed by remember(photo.image.fullsize) { mutableStateOf(false) }
    if (failed) return
    AsyncImage(
        photo.image.fullsize,
        contentDescription = null,
        modifier =
            modifier
                .size(THUMBNAIL)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics { contentDescription = described }
                .handCursor()
                .testTag(OFFICIAL_PHOTO_TAG),
        contentScale = ContentScale.Crop,
        onError = { failed = true },
    )
}

/** An official [photo], 16:9 cropped from the centre, opening the viewer through [onOpen]; [credit] under it when it has one. */
@Composable
private fun OfficialPhotoBlock(
    photo: OfficialPhotoView,
    label: AppText?,
    credit: MediaCredit?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val described = label?.string().orEmpty()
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
                        .clickable(role = Role.Button, onClick = onOpen)
                        .semantics { contentDescription = described }
                        .handCursor()
                        .testTag(OFFICIAL_PHOTO_TAG),
                contentScale = ContentScale.Crop,
                onError = { failed = true },
            )
        credit?.let { MediaCreditLine(it) }
    }
}

/**
 * Official [paragraphs] folded to [foldedLines] lines, with More when they run past them and Less once shown whole ([expanded]), the
 * control sending [onToggle]; then [credit].
 */
@Composable
@Suppress("LongParameterList") // The text, its fold, its credit and its control.
private fun OfficialTextBlock(
    paragraphs: ImmutableList<String>,
    expanded: Boolean,
    foldedLines: Int,
    credit: MediaCredit?,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (paragraphs.isEmpty()) return
    // Whether the folded text ran past its lines, measured as it's laid out; once shown whole the control stays to fold it again.
    var overflows by remember(paragraphs) { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                maxLines = foldedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { overflows = it.hasVisualOverflow },
            )
        }
        if (expanded || overflows) {
            val label = PathMediaTexts.toggleLabel(expanded).string()
            AppTextButton(onClick = onToggle, Modifier.semantics { contentDescription = label }.testTag(DESCRIPTION_TOGGLE_TAG)) {
                Text(PathMediaTexts.toggle(expanded).string())
            }
        }
        credit?.let { MediaCreditLine(it) }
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

/** A section's photo's side: about the height of its description's three folded lines. */
private val THUMBNAIL = 72.dp

/** How many lines a section's description shows folded: fewer than the trail's, since its rows follow at once. */
private const val SECTION_FOLDED_LINES = 3

internal const val OFFICIAL_PHOTO_TAG = "official-photo"
internal const val OFFICIAL_DESCRIPTION_TAG = "official-description"
internal const val DESCRIPTION_TOGGLE_TAG = "description-toggle"
internal const val SECTION_MEDIA_TAG = "section-media"
