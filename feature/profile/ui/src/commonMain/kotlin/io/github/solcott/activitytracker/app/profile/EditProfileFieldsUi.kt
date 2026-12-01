package io.github.solcott.activitytracker.app.profile

// The fields inside edit profile's detail strips (EditProfileUi).

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.MenuField
import io.github.solcott.activitytracker.app.ui.PastDateField
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuEntry
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuShape
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.countryName
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_birth_date
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_birth_date_choose
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_clear
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_country
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_gender
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_gender_describe
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_not_set
import io.github.solcott.activitytracker.data.profile.CalendarDate
import io.github.solcott.activitytracker.data.text.stripDiacritics
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** Height in cm, or in feet and inches side by side for imperial. */
@Composable
internal fun HeightFields(state: EditProfileState, modifier: Modifier = Modifier) {
    val isError = !state.heightValid
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    when (state.units) {
        UnitSystem.Metric ->
            AppTextField(
                state.height,
                modifier = modifier.fillMaxWidth(),
                enabled = state.loaded,
                label = state.heightLabel.string(),
                isError = isError,
                keyboardOptions = keyboard,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
        UnitSystem.Imperial ->
            Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    state.height,
                    modifier = Modifier.weight(1f),
                    enabled = state.loaded,
                    label = state.heightLabel.string(),
                    isError = isError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                AppTextField(
                    state.heightInches,
                    modifier = Modifier.weight(1f),
                    enabled = state.loaded,
                    label = EditProfileTexts.inchesBeside.string(),
                    isError = isError,
                    keyboardOptions = keyboard,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
    }
}

/** A country chosen by typing part of its localized name. [code] is ISO 3166-1 alpha-2, or empty. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CountryField(
    code: String,
    onSelect: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val countries = remember {
        CountrySearch.sorted(CountrySearch.codes.map { CountryName(it, countryName(it), searchKey(countryName(it))) })
    }
    val selectedName = if (code.isEmpty()) "" else countryName(code)
    val query = rememberTextFieldState(selectedName)
    // The name shows once the profile has loaded, and again after a pick.
    SideEffect(selectedName) { query.setTextAndPlaceCursorAtEnd(selectedName) }
    var expanded by remember { mutableStateOf(false) }
    val typed = query.text.toString()
    val matches = if (typed == selectedName) countries else CountrySearch.matches(countries, searchKey(typed.trim()))
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it && enabled }, modifier = modifier) {
        AppTextField(
            query,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled).fillMaxWidth(),
            enabled = enabled,
            label = stringResource(Res.string.edit_profile_country),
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
                query.setTextAndPlaceCursorAtEnd(selectedName)
            },
        ) {
            AppMenuEntry(
                stringResource(Res.string.edit_profile_not_set),
                onClick = {
                    onSelect("")
                    expanded = false
                },
            )
            matches.forEach { (countryCode, name) ->
                AppMenuEntry(
                    name,
                    onClick = {
                        onSelect(countryCode)
                        query.setTextAndPlaceCursorAtEnd(name)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Folds case and accents, so "cote" finds "Côte d'Ivoire". */
private fun searchKey(text: String): String = stripDiacritics(text).lowercase()

/** A past date from the date picker, stored as `YYYY-MM-DD` ([date], empty when unset) and [shown] written out. */
@Composable
internal fun BirthDateField(
    date: String,
    shown: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    PastDateField(
        shown = shown,
        label = stringResource(Res.string.edit_profile_birth_date),
        chooseLabel = stringResource(Res.string.edit_profile_birth_date_choose),
        clearLabel = stringResource(Res.string.edit_profile_clear),
        pickedMillis = CalendarDate.toPickerMillis(date),
        onPick = { onChange(CalendarDate.fromPickerMillis(it)) },
        onClear = if (date.isNotEmpty()) ({ onChange("") }) else null,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
    )
}

/** One of the known genders, or the athlete's own words ([GenderChoices]). The gender is empty when unset. */
@Composable
internal fun GenderField(
    state: EditProfileState,
    onPick: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    // Kept until a known value is chosen, so clearing the description doesn't hide its field.
    var choseSelfDescribe by remember { mutableStateOf(false) }
    val gender = state.gender.text.toString()
    val chosen = GenderChoices.chosen(gender, choseSelfDescribe)
    val labels = GenderChoices.all.associateWith { GenderChoices.label(it).string() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val items =
            labels
                .map { (choice, label) ->
                    AppMenuItem(label, checked = choice == chosen) {
                        choseSelfDescribe = choice == GenderChoices.SELF_DESCRIBE
                        onPick(GenderChoices.valueFor(choice, gender))
                    }
                }
                .toImmutableList()
        MenuField(
            labels.getValue(chosen),
            stringResource(Res.string.edit_profile_gender),
            items,
            Modifier.fillMaxWidth(),
            enabled = enabled,
        )
        if (GenderChoices.selfDescribes(gender, choseSelfDescribe)) {
            DetailTextField(state, state.gender, stringResource(Res.string.edit_profile_gender_describe), enabled = enabled)
        }
    }
}
