package io.github.solcott.activitytracker.app.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.SkyBackdrop
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import org.jetbrains.compose.resources.stringResource

/**
 * Android's sign-in (ui/phone-sky): the app's name and headline large in the sky, then the promises or the notice, with the controls pinned
 * at thumb height on a phone and following in one centred column on a wider window. While the handle's suggestions show, the keyboard is
 * up: the sky keeps only the app's name, and gives the rest to their tile. It gives way too in a window short for its text ([SkyRoom]), so
 * a notice shows whole.
 */
@Composable
internal fun SkyLogin(state: LoginState, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pinned = WindowWidth.of(maxWidth, maxHeight) == WindowWidth.Compact
        val density = LocalDensity.current
        val bars = with(density) { WindowInsets.safeDrawing.run { getTop(density) + getBottom(density) }.toDp() }
        val room = SkyRoom.of((maxHeight - bars) / density.fontScale, notice = state.notice != null)
        val column = Modifier.readableWidth(LOGIN_MAX_WIDTH).fillMaxWidth().padding(horizontal = 24.dp)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
            if (pinned && suggestionsInSlot(state)) {
                SkyBackdrop(ranges = LOW_RANGES) { SkyHeadline(SkyRoom.Name, column) }
                Box(column.weight(1f).padding(vertical = 16.dp), contentAlignment = Alignment.BottomCenter) {
                    HandleSuggestionsTile(state.suggestions)
                }
            } else {
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    SkyBackdrop(ranges = if (room == SkyRoom.Full) FULL_RANGES else LOW_RANGES) { SkyHeadline(room, column) }
                    Column(column.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        NoticeOrPromises(state)
                        if (!pinned) SignInControls(state)
                    }
                }
            }
            if (pinned) Box(column.padding(bottom = 16.dp)) { SignInControls(state) }
        }
    }
}

/** What sign-in's sky has room for: everything, a smaller headline over low ranges, or only the app's name over them. */
private enum class SkyRoom {
    Full,
    Low,
    Name;

    companion object {
        /**
         * For a window with [height] clear of the system's bars at the usual text size; a [notice] in a short one takes the headline's
         * room.
         */
        fun of(height: Dp, notice: Boolean): SkyRoom =
            when {
                height >= 640.dp -> Full
                height >= 480.dp && !notice -> Low
                else -> Name
            }
    }
}

/** The app's name, and as [room] allows the headline under it at the size of a front page, clear of the status bar the sky runs under. */
@Composable
private fun SkyHeadline(room: SkyRoom, modifier: Modifier = Modifier) {
    Column(
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .then(modifier)
            .padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (room == SkyRoom.Full) 20.dp else 8.dp),
    ) {
        Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (room != SkyRoom.Name) {
            Text(
                LoginTexts.headline(compact = true).string(),
                Modifier.semantics { heading() },
                style = if (room == SkyRoom.Full) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private val FULL_RANGES = 120.dp
private val LOW_RANGES = 40.dp
