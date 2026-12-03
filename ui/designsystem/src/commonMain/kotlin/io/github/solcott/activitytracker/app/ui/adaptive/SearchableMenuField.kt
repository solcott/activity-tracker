package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd

/**
 * A choice among many, made by typing part of its name (a country, a time zone): a field showing [selected] (the chosen option's label, or
 * empty), whose typing opens a menu of [options]' matches for the text typed, or of every option ([options] of null) while the text is
 * still [selected]. Picking one sends it to [onPick] and shows its [optionLabel]; closing the menu puts [selected] back. [noneLabel], when
 * given, leads the menu with an entry that clears the choice ([onNone]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SearchableMenuField(
    selected: String,
    label: String,
    options: (typed: String?) -> List<T>,
    optionLabel: @Composable (T) -> String,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    noneLabel: String? = null,
    onNone: () -> Unit = {},
) {
    val query = rememberTextFieldState(selected)
    // The choice shows once it's known (a profile loading), and again after a pick.
    SideEffect(selected) { query.setTextAndPlaceCursorAtEnd(selected) }
    var expanded by remember { mutableStateOf(false) }
    val typed = query.text.toString()
    val matches = remember(options, typed, selected) { options(typed.takeIf { it != selected }) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it && enabled }, modifier = modifier) {
        AppTextField(
            query,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled).fillMaxWidth(),
            enabled = enabled,
            label = label,
            trailingIcon = { PlatformIcon(AppIcon.DropDown, null) },
            // Typing opens the menu; setting the text from code doesn't.
            inputTransformation = InputTransformation { expanded = true },
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        ExposedDropdownMenu(
            expanded = expanded,
            shape = AppMenuShape,
            onDismissRequest = {
                expanded = false
                query.setTextAndPlaceCursorAtEnd(selected)
            },
        ) {
            noneLabel?.let {
                AppMenuEntry(
                    it,
                    onClick = {
                        onNone()
                        expanded = false
                    },
                )
            }
            matches.forEach { option ->
                val shown = optionLabel(option)
                AppMenuEntry(
                    shown,
                    onClick = {
                        onPick(option)
                        query.setTextAndPlaceCursorAtEnd(shown)
                        expanded = false
                    },
                )
            }
        }
    }
}
