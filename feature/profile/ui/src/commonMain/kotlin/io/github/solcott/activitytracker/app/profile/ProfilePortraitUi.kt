package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.avatarInitial
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.BlurredMedia
import io.github.solcott.activitytracker.app.ui.DomainBadge
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.TitlePlace
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.DuskColors
import io.github.solcott.activitytracker.app.ui.adaptive.OverPhoto
import io.github.solcott.activitytracker.app.ui.adaptive.PortraitBadge
import io.github.solcott.activitytracker.app.ui.adaptive.PortraitLetter
import io.github.solcott.activitytracker.app.ui.adaptive.PortraitShade
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.label_show
import io.github.solcott.activitytracker.data.moderation.BlurReason
import org.jetbrains.compose.resources.stringResource

/**
 * A profile's portrait (profile/profile-page, DESIGN.md "Profile portrait"): everywhere but the You tab, the athlete's photo heads the page
 * with their name, handle and badges in white over a shade at its foot. On a phone it fills the window's width from its top, under the bar;
 * on a phone on its side and between a phone and a side pane it is a dusk band with the photo beside the words; in a side pane a card with
 * rounded corners. With no photo, or one that fails, the ground is the app's dusk with the name's initial, very large. [title] hears where
 * the name is, and [actions] are what the web, which draws no bar over it, keeps on it.
 */
@Composable
internal fun ProfilePortraitHeader(
    state: ProfileState,
    place: PortraitPlace,
    title: TitlePlace,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val profile = state.profile ?: return
    var failed by remember { mutableStateOf<String?>(null) }
    val url = profile.avatar?.takeUnless { it == failed }
    val initial = avatarInitial(LabelText.name(profile).string()).string()
    val blur = state.avatarBlur.takeIf { url != null }
    val onReveal = { state.revealed.eventSink(profile.did.value) }
    val picture: @Composable (Modifier, Boolean) -> Unit = { pictureModifier, letter ->
        Box(pictureModifier.clipToBounds(), contentAlignment = Alignment.Center) {
            if (url == null) {
                if (letter) PortraitInitial(initial, LETTER_SIZE)
            } else {
                BlurredMedia(blur, revealed = false, onReveal = null, Modifier.fillMaxSize(), compact = true) {
                    AsyncImage(
                        url,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onError = { failed = url },
                    )
                }
            }
        }
    }
    DuskColors {
        val ground = MaterialTheme.colorScheme.surface
        when (place.form) {
            PortraitForm.Full ->
                Box(modifier.fillMaxWidth().underBar(place.coveredTop).background(ground).clipToBounds()) {
                    picture(Modifier.matchParentSize(), true)
                    if (place.coveredTop > 0.dp) TopShade()
                    OverPhotoWords(state, place, place.side, blur, onReveal, title)
                    actions?.let { PortraitActions(it, Modifier.align(Alignment.TopEnd)) }
                }

            PortraitForm.Band ->
                Box(modifier.fillMaxWidth().underBar(place.coveredTop).background(ground).clipToBounds()) {
                    if (url == null) {
                        Box(Modifier.matchParentSize()) { PortraitInitial(initial, place.side * 2) }
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(top = place.coveredTop, start = place.start, end = place.end)
                            .padding(vertical = WORDS_INSET),
                        horizontalArrangement = Arrangement.spacedBy(WORDS_INSET),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (url != null) {
                            // Its square has room for Show alone.
                            Box(Modifier.size(place.side).clip(CARD_SHAPE), contentAlignment = Alignment.Center) {
                                picture(Modifier.matchParentSize(), false)
                                blur?.let { ShowButton(it, onReveal, small = true) }
                            }
                        }
                        PortraitWords(state, title, Modifier.weight(1f))
                    }
                    actions?.let { PortraitActions(it, Modifier.align(Alignment.TopEnd)) }
                }

            PortraitForm.Pane ->
                BoxWithConstraints(modifier.fillMaxWidth()) {
                    val width = maxWidth
                    Box(Modifier.fillMaxWidth().clip(CARD_SHAPE).background(ground)) {
                        picture(Modifier.matchParentSize(), true)
                        OverPhotoWords(state, place.copy(coveredTop = 0.dp), width, blur, onReveal, title)
                        actions?.let { PortraitActions(it, Modifier.align(Alignment.TopEnd)) }
                    }
                }
        }
    }
}

/** The words at the foot of a photo at least [side] high, on their shade, with a blurred photo's Show in the room over them. */
@Composable
@Suppress("LongParameterList") // The profile, its place and what a covered photo asks.
private fun OverPhotoWords(
    state: ProfileState,
    place: PortraitPlace,
    side: Dp,
    blur: BlurReason?,
    onReveal: () -> Unit,
    title: TitlePlace,
) {
    Column(Modifier.fillMaxWidth().heightIn(min = side)) {
        Spacer(Modifier.height(place.coveredTop))
        Box(Modifier.weight(1f).fillMaxWidth().heightIn(min = if (blur == null) 0.dp else COVER_ROOM), Alignment.Center) {
            blur?.let { ShowButton(it, onReveal) }
        }
        PortraitWords(
            state,
            title,
            Modifier.fillMaxWidth().shaded().padding(start = place.start, end = place.end).padding(WORDS_INSET),
        )
    }
}

/** The name as the page's headline, smaller once it takes more than one line and never cut off, the handle and the badges. */
@Composable
private fun PortraitWords(state: ProfileState, title: TitlePlace, modifier: Modifier = Modifier) {
    val profile = state.profile ?: return
    val name = ProfileTexts.title(profile).string()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BoxWithConstraints {
            val measurer = rememberTextMeasurer()
            val large = nameStyle(ProfilePortrait.NAME_SIZE)
            val width = constraints.maxWidth
            val wraps = remember(name, large, width) { measurer.measure(name, large, softWrap = false).size.width > width }
            SelectableText {
                Text(
                    name,
                    Modifier.onPlaced(title::placed).semantics { heading() },
                    style = if (wraps) nameStyle(ProfilePortrait.NAME_SIZE_WRAPPED) else large,
                )
            }
        }
        // The handle repeats the name when there's no display name; it then says nothing new.
        LabelText.handleLine(profile.handle.value)
            ?.takeIf { profile.displayName != null }
            ?.let {
                SelectableText {
                    Text(
                        it.string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        // The page's badge fill is the colour of the shade over a light photo: these let the photo through.
        val colors = MaterialTheme.colorScheme.copy(surfaceContainerHighest = PortraitBadge, onSurfaceVariant = Color.White)
        MaterialTheme(colorScheme = colors) { PortraitBadges(state) }
    }
}

/** What's between the viewer and the athlete, and an organization's kind and verified domain. */
@Composable
internal fun PortraitBadges(state: ProfileState) {
    val profile = state.profile ?: return
    val organization = state.organization
    val approves = organization == null && state.approvesFollowers
    val athleteMarks = state.followsYou || approves || state.identityMarks.showsAny
    if (organization == null && !athleteMarks) return
    ProfileIdentityBadges(
        state,
        profile,
        before = {
            organization?.let { org ->
                MarkBadge(org.kind.string())
                org.domain?.let { DomainBadge(it, organizationClass = org.organizationClass) }
            }
        },
        after = { if (approves) MarkBadge(ProfileTexts.approvesFollowers.string(), icon = AppIcon.Lock) },
    )
}

@Composable
@ReadOnlyComposable
private fun nameStyle(size: Int): TextStyle =
    MaterialTheme.typography.headlineLarge.copy(fontSize = size.sp, lineHeight = (size * NAME_LINE).sp, fontWeight = FontWeight.Bold)

/** The very large initial where there's no photo, standing off the trailing edge; it keeps its size at every text size. Decoration. */
@Composable
private fun PortraitInitial(initial: String, size: Dp) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Box(Modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.CenterEnd) {
        Text(
            initial,
            Modifier.wrapContentSize(Alignment.CenterEnd, unbounded = true).offset(x = size * LETTER_OUT, y = -size * LETTER_UP),
            color = PortraitLetter,
            style = TextStyle(fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Bold),
        )
    }
}

/** What a blurred photo says, with Show. */
@Composable
private fun ShowButton(reason: BlurReason, onReveal: () -> Unit, small: Boolean = false) {
    val label = ModerationTexts.show(reason).string()
    AppSecondaryButton(onClick = onReveal, container = OverPhoto) {
        // The small one still says why to a screen reader.
        if (small) {
            Text(stringResource(Res.string.label_show), Modifier.semantics { contentDescription = label })
        } else {
            Text(label)
        }
    }
}

@Composable
private fun PortraitActions(actions: @Composable RowScope.() -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), content = actions)
}

/** Keeps the status bar and the bar's buttons clear of a bright photo: whole behind the status bar, then easing out by [TOP_SHADE]. */
@Composable
private fun TopShade() {
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val shade = Color.Black.copy(alpha = TOP_SHADE_ALPHA)
    Column {
        Spacer(Modifier.fillMaxWidth().height(status).background(shade))
        Spacer(
            Modifier.fillMaxWidth()
                .height(maxOf(TOP_SHADE - status, TOP_SHADE_EASE))
                .background(Brush.verticalGradient(listOf(shade, Color.Transparent))),
        )
    }
}

/** [PortraitShade] behind the words from their top down, easing to nothing over [SHADE_EASE] above them. */
private fun Modifier.shaded(): Modifier = drawBehind {
    val ease = SHADE_EASE.toPx()
    drawRect(
        Brush.verticalGradient(listOf(PortraitShade.copy(alpha = 0f), PortraitShade), startY = -ease, endY = 0f),
        topLeft = Offset(0f, -ease),
        size = Size(size.width, ease),
    )
    drawRect(PortraitShade)
}

/** Runs from the window's top, under the bar that covers [top] of the page. */
private fun Modifier.underBar(top: Dp): Modifier = layout { measurable, constraints ->
    val under = top.roundToPx()
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - under).coerceAtLeast(0)) { placeable.place(0, -under) }
}

private val CARD_SHAPE = RoundedCornerShape(ProfilePortrait.CORNER.dp)
private val WORDS_INSET = ProfilePortrait.WORDS_INSET.dp
private val SHADE_EASE = ProfilePortrait.SHADE_EASE.dp
private val LETTER_SIZE = ProfilePortrait.LETTER_SIZE.dp
private val COVER_ROOM = 72.dp
private val TOP_SHADE = 110.dp
private val TOP_SHADE_EASE = 64.dp
private const val TOP_SHADE_ALPHA = 0.55f
private const val NAME_LINE = 1.15f
private const val LETTER_OUT = 0.08f
private const val LETTER_UP = 0.04f
