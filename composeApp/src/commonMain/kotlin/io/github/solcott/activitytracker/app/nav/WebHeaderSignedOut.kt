package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.login.LoginTexts
import io.github.solcott.activitytracker.app.ui.adaptive.collectIsFocusVisibleAsState
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeColors
import io.github.solcott.activitytracker.app.ui.adaptive.withoutFocus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.login_sign_in
import org.jetbrains.compose.resources.stringResource

/**
 * Signed out: nothing to browse, so the mark, then Sign in and Create an account (only Sign in, as the pill, in a [compact] bar); the mark
 * alone while sign-in finishes.
 */
@Composable
internal fun RowScope.SignedOutBar(mode: WebHeaderMode.SignedOut, compact: Boolean) {
    val signIn = stringResource(Res.string.login_sign_in)
    Wordmark(onClick = mode.home)
    Spacer(Modifier.weight(1f))
    if (mode.signingIn()) return
    if (compact) {
        SkyPill(signIn, onClick = mode.signIn, Modifier.testTag(WebHeaderTags.SIGN_IN))
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            HeaderTextLink(signIn, onClick = mode.signIn, Modifier.testTag(WebHeaderTags.SIGN_IN))
            SkyPill(
                LoginTexts.createAccount.string(),
                onClick = mode.createAccount,
                Modifier.testTag(WebHeaderTags.CREATE_ACCOUNT),
            )
        }
    }
}

/** A white text link in the bar, muted until hovered or focused (then underlined), as the destinations are. */
@Composable
private fun HeaderTextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = webChromeColors()
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusVisibleAsState()
    val shape = RoundedCornerShape(6.dp)
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(textDecoration = if (hovered || focused) TextDecoration.Underline else null),
        color = if (hovered || focused) colors.onSky else colors.onSkyMuted,
        modifier =
            modifier
                .skyFocusRing(focused, colors.onSky, shape)
                .clip(shape)
                .hoverable(interactions)
                .clickable(interactions, indication = null, role = Role.Button, onClick = onClick)
                .handCursor()
                .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** The bar's one filled action, a white pill with violet text: Add activity's shape, for Create an account or a phone's Sign in. */
@Composable
private fun SkyPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = webChromeColors()
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusVisibleAsState()
    Box(
        modifier
            .skyFocusRing(focused, colors.onSky, CircleShape)
            .clip(CircleShape)
            .background(colors.onSky)
            .indication(interactions.withoutFocus(), ripple(color = colors.sky))
            .clickable(interactions, indication = null, role = Role.Button, onClick = onClick)
            .handCursor()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.sky, maxLines = 1)
    }
}
