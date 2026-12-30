package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.textfield.TextFieldState

/**
 * A text field over a [TextFieldState]. It is an outlined field with a floating [label]. A [placeholder] always shows in an empty field,
 * with the [label] floating above it. A [warning] (a reserved name) shows in [supportingText]'s place in the warning tone, muted text after
 * the warning glyph (DESIGN.md "The Semantic Colours Only Rule"), never the error colour, and an error's text wins over it. [borderless]
 * leaves the outline to the surface it sits on, which then shows its focus. [derived] is a value worked out from other fields: it can't be
 * typed or focused, and stays readable, unlike a field that is only disabled.
 *
 * Tab and Shift+Tab always move focus on (ui/accessibility), even in a field of several lines, which would otherwise take Tab as a
 * character (a filtered field drops it, and focus never leaves).
 */
@Composable
fun AppTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    supportingText: String? = null,
    warning: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    borderless: Boolean = false,
    derived: Boolean = false,
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        state = state,
        modifier =
            modifier.onPreviewKeyEvent { event ->
                if (event.key != Key.Tab) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) {
                    focus.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
                }
                true
            },
        enabled = enabled && !derived,
        readOnly = readOnly,
        isError = isError,
        label = label?.let { { Text(it) } },
        labelPosition = TextFieldLabelPosition.Cutout(isAlwaysMinimized = placeholder != null),
        placeholder = placeholder?.let { { Text(it) } },
        supportingText =
            when {
                warning != null && !isError -> {
                    {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Top) {
                            PlatformIcon(AppIcon.Warning, null, size = 14.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(warning)
                        }
                    }
                }
                else -> supportingText?.let { { Text(it) } }
            },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = lineLimits,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        colors =
            if (derived) {
                val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                OutlinedTextFieldDefaults.colors(disabledTextColor = quiet, disabledLabelColor = quiet)
            } else if (borderless) {
                OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent)
            } else {
                OutlinedTextFieldDefaults.colors()
            },
    )
}
