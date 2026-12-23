package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.search_clear
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.clearText
import org.jetbrains.compose.resources.stringResource

/**
 * A one-line search box over [query]: a search icon, a clear button while it holds text, and a Search key that hides the keyboard. With
 * [autoFocus], it opens ready to type, unless coming back to a search already made or [LocalAutoFocus] is off. [floating] over a map it is
 * a pill in the map controls' surface and shadow, ringed in violet while it has the focus.
 */
@Composable
fun SearchField(
    query: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    floating: Boolean = false,
) {
    val focus = remember { FocusRequester() }
    if (autoFocus && LocalAutoFocus.current) SideEffect(Unit) { if (query.text.isEmpty()) focus.requestFocus() }
    if (floating) {
        var focused by remember { mutableStateOf(false) }
        Surface(
            modifier.onFocusChanged { focused = it.hasFocus },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = FLOATING_SHADOW,
            border = if (focused) BorderStroke(FOCUS_BORDER, MaterialTheme.colorScheme.primary) else null,
        ) {
            SearchBox(query, placeholder, Modifier.fillMaxWidth().focusRequester(focus), borderless = true)
        }
    } else {
        SearchBox(query, placeholder, modifier.focusRequester(focus))
    }
}

@Composable
private fun SearchBox(query: TextFieldState, placeholder: String, modifier: Modifier = Modifier, borderless: Boolean = false) {
    val keyboard = LocalSoftwareKeyboardController.current
    AppTextField(
        query,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = { PlatformIcon(AppIcon.Search, null) },
        trailingIcon = {
            if (query.text.isNotEmpty()) {
                AppIconButton(
                    AppIcon.Clear,
                    stringResource(Res.string.search_clear),
                    onClick = { query.clearText() },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { keyboard?.hide() },
        borderless = borderless,
    )
}

private val FLOATING_SHADOW = 2.dp
private val FOCUS_BORDER = 2.dp
