package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.collectIsFocusVisibleAsState
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeColors
import io.github.solcott.activitytracker.app.ui.handleLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.composeApp.resources.export_data
import io.github.solcott.activitytracker.composeApp.resources.profile_title
import io.github.solcott.activitytracker.composeApp.resources.settings_title
import io.github.solcott.activitytracker.composeApp.resources.web_footer_about
import io.github.solcott.activitytracker.composeApp.resources.web_footer_explore
import io.github.solcott.activitytracker.composeApp.resources.web_footer_privacy
import io.github.solcott.activitytracker.composeApp.resources.web_footer_signed_in_as
import io.github.solcott.activitytracker.composeApp.resources.web_footer_source
import io.github.solcott.activitytracker.composeApp.resources.web_footer_tagline
import org.jetbrains.compose.resources.stringResource

/** The signed-in footer's links: Explore's destinations, You's pages, and the athlete's [handle] (null leaves it out). */
@Stable
internal class WebFooterLinks(
    val select: (TopLevelDestination) -> Unit,
    val openSettings: () -> Unit,
    val openExport: () -> Unit,
    val handle: String?,
)

/**
 * What the site's footer says ([WebChromeFooter]): the wordmark and what the app is, then, signed in ([links]), Explore (Feed, Search,
 * Clubs) and You (Profile, Settings, Export your data, which Account holds), and About: Privacy (the AppView's page, in a new tab, when
 * [privacyUrl] is set), Source code (the repository, in a new tab, when [sourceUrl] is set: debug builds) and, signed in, who is signed in
 * (the handle, opening the profile). Signed out ([links] null) it holds the wordmark and About alone. In a compact window Explore and You
 * sit under the wordmark, and About folds into one muted line under them (ui/web-shell).
 */
@Composable
internal fun WebFooter(links: WebFooterLinks?, privacyUrl: String?, sourceUrl: String?) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < WindowWidth.MEDIUM_MIN) CompactFooter(links, privacyUrl, sourceUrl) else WideFooter(links, privacyUrl, sourceUrl)
    }
}

/** About's links that every footer has: Privacy and Source code, each where its URL is set, opening in a new tab. */
@Composable
private fun aboutLinks(privacyUrl: String?, sourceUrl: String?): List<Pair<String, () -> Unit>> {
    val uriHandler = LocalUriHandler.current
    val privacy = stringResource(Res.string.web_footer_privacy)
    val source = stringResource(Res.string.web_footer_source)
    return listOfNotNull(
        privacyUrl?.let { url -> privacy to { uriHandler.openUri(url) } },
        sourceUrl?.let { url -> source to { uriHandler.openUri(url) } },
    )
}

/** A compact window's footer: the wordmark, Explore and You side by side when signed in, and About folded into one muted line. */
@Composable
private fun CompactFooter(links: WebFooterLinks?, privacyUrl: String?, sourceUrl: String?) {
    val about = aboutLinks(privacyUrl, sourceUrl)
    val colors = webChromeColors()
    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
        FooterName()
        if (links != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                FooterExplore(links, Modifier.weight(1f))
                FooterYou(links, Modifier.weight(1f))
            }
        }
        // About, folded into one muted line: "Privacy · Source code · @alice.test", each part a link.
        FlowRow(Modifier.testTag(WebFooterTags.ABOUT_LINE), verticalArrangement = Arrangement.Center) {
            val handle = links?.let { shown -> shown.handle?.let { handleLabel(it) to { shown.select(TopLevelDestination.You) } } }
            val parts = about + listOfNotNull(handle)
            parts.forEachIndexed { i, (text, open) ->
                if (i > 0) {
                    Text(
                        " · ",
                        Modifier.align(Alignment.CenterVertically).clearAndSetSemantics {},
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onDuskMuted,
                    )
                }
                FooterLink(text, small = true, onClick = open)
            }
        }
    }
}

/** A wide window's footer: the wordmark, Explore and You when signed in, and About's column at the right. */
@Composable
private fun WideFooter(links: WebFooterLinks?, privacyUrl: String?, sourceUrl: String?) {
    val about = aboutLinks(privacyUrl, sourceUrl)
    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        // Signed out, About keeps its column at the right, where it sits signed in.
        FooterName(Modifier.weight(if (links != null) 2f else 4f))
        if (links != null) {
            FooterExplore(links, Modifier.weight(1f))
            FooterYou(links, Modifier.weight(1f))
        }
        FooterColumn(stringResource(Res.string.web_footer_about), Modifier.weight(1f).testTag(WebFooterTags.ABOUT_COLUMN)) {
            about.forEach { (text, open) -> FooterLink(text, onClick = open) }
            links?.let { shown -> shown.handle?.let { handle -> SignedInAs(handle) { shown.select(TopLevelDestination.You) } } }
        }
    }
}

/** "Signed in as @alice.test" on one line where it fits, the handle a link underlined at rest. */
@Composable
private fun SignedInAs(handle: String, openProfile: () -> Unit) {
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.web_footer_signed_in_as) + " ",
            style = MaterialTheme.typography.bodyMedium,
            color = webChromeColors().onDuskMuted,
        )
        FooterLink(handleLabel(handle), underlined = true, onClick = openProfile)
    }
}

/** The app's name and what it is. */
@Composable
private fun FooterName(modifier: Modifier = Modifier) {
    val colors = webChromeColors()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.app_name),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.onDusk,
        )
        Text(
            stringResource(Res.string.web_footer_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onDuskMuted,
            // Wide enough for the tagline's first sentence and no more, so each of its two sentences keeps a line of its own.
            modifier = Modifier.widthIn(max = 345.dp),
        )
    }
}

/** Explore: Feed, Explore and Clubs. */
@Composable
private fun FooterExplore(links: WebFooterLinks, modifier: Modifier = Modifier) {
    FooterColumn(stringResource(Res.string.web_footer_explore), modifier) {
        listOf(TopLevelDestination.Feed, TopLevelDestination.Explore, TopLevelDestination.Clubs).forEach { destination ->
            FooterLink(destination.title.string()) { links.select(destination) }
        }
    }
}

/** You: Profile, Settings and Export your data. */
@Composable
private fun FooterYou(links: WebFooterLinks, modifier: Modifier = Modifier) {
    FooterColumn(TopLevelDestination.You.title.string(), modifier) {
        FooterLink(stringResource(Res.string.profile_title)) { links.select(TopLevelDestination.You) }
        FooterLink(stringResource(Res.string.settings_title), onClick = links.openSettings)
        FooterLink(stringResource(Res.string.export_data), onClick = links.openExport)
    }
}

@Composable
private fun FooterColumn(title: String, modifier: Modifier = Modifier, links: @Composable () -> Unit) {
    val colors = webChromeColors()
    Column(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.onDusk,
            modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
        )
        links()
    }
}

/** The footer's About, as tests find it: a column on a wide window, one line on a compact one. */
internal object WebFooterTags {
    const val ABOUT_COLUMN = "web-footer-about"
    const val ABOUT_LINE = "web-footer-about-line"
}

/**
 * A footer link: muted, white and underlined while hovered or focused; an [underlined] one (a handle within a line of text) is underlined
 * at rest too. A [small] one (compact About's line) keeps a full touch target around its smaller text.
 */
@Composable
private fun FooterLink(text: String, small: Boolean = false, underlined: Boolean = false, onClick: () -> Unit) {
    val colors = webChromeColors()
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusVisibleAsState()
    val lit = hovered || focused
    Text(
        text,
        style =
            (if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium).copy(
                textDecoration = if (lit || underlined) TextDecoration.Underline else null,
            ),
        color = if (lit) colors.onDusk else colors.onDuskMuted,
        modifier =
            Modifier.hoverable(interactions)
                .clickable(interactions, indication = null, role = Role.Button, onClick = onClick)
                .handCursor()
                .then(if (small) Modifier.heightIn(min = 48.dp).wrapContentHeight() else Modifier)
                .padding(vertical = 4.dp),
    )
}
