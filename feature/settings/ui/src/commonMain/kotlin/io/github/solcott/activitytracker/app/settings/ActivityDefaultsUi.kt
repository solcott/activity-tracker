package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionTexts
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.Explanation
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanationGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.detail_visibility_heading
import io.github.solcott.activitytracker.composeApp.resources.settings_activity_defaults
import io.github.solcott.activitytracker.composeApp.resources.settings_defaults_activity
import io.github.solcott.activitytracker.composeApp.resources.settings_sharing
import io.github.solcott.activitytracker.composeApp.resources.settings_sharing_heading
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Who new activities and each detail category start out shown to (ui/settings-layout): a strip for new activities, then a card of strips,
 * one per category, each summarising its audience and opening to the four audiences with who each is. A category's choices wider than new
 * activities show unavailable. The notes are one line with More.
 */
@CircuitInject(ActivityDefaultsScreen::class, SessionScope::class)
@Composable
fun ActivityDefaultsUi(state: ActivityDefaultsState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.settings_activity_defaults),
                onBack = { state.eventSink(ActivityDefaultsEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.saveWaiting) SaveWaitingNote()
            state.readError?.let { ErrorRetryRow(it, { state.eventSink(ActivityDefaultsEvent.Retry) }) }
            state.defaults?.let { Defaults(state, it) }
            Photos(state)
            Sharing(state)
            state.error?.let { ErrorText(it) }
        }
    }
}

/** The strips: new activities first, then the categories; one open at a time on the page. */
@Composable
private fun Defaults(state: ActivityDefaultsState, defaults: VisibilityFields, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The open strip: ACTIVITY, a category's token, or none; kept across a rotation.
        var open by rememberSaveable { mutableStateOf<String?>(null) }
        val toggle = { key: String -> open = if (open == key) null else key }
        val enabled = state.canChange
        val status = SettingsTexts.defaultsStatus(defaults, state.saving)
        SettingsGroup(null, first = true) {
            ChoiceStrip(
                stringResource(Res.string.settings_defaults_activity),
                LabelText.visibility(defaults.activity).string(),
                SettingsTexts.activityOptions(defaults).toImmutableList(),
                defaults.activity,
                enabled,
                isOpen = open == ACTIVITY,
                onToggle = { toggle(ACTIVITY) },
                onSelect = { defaults.eventSink(VisibilityEvent.ActivityChanged(it)) },
            )
        }
        if (defaults.categories.isNotEmpty()) {
            SettingsGroup(stringResource(Res.string.detail_visibility_heading)) {
                val options = SettingsTexts.categoryOptions(defaults).toImmutableList()
                AppStripRows(defaults.categories) { _, category ->
                    ChoiceStrip(
                        VisibilityTexts.categoryName(defaults, category.category).string(),
                        LabelText.visibility(category.visibility).string(),
                        options,
                        category.visibility,
                        enabled,
                        isOpen = open == category.category,
                        onToggle = { toggle(category.category) },
                        onSelect = { defaults.eventSink(VisibilityEvent.CategoryChanged(category.category, it)) },
                        explanation = VisibilityTexts.categoryHelp(category.category)?.let(::ExplanationText),
                    )
                }
            }
        }
        // Followers' meaning while it's chosen anywhere, then saving, or why nothing can be chosen, in place of the page's explanation.
        VisibilityTexts.followersExplanation(defaults)?.let { Explanation(it) }
        SettingNote(SettingsTexts.defaultsExplanation, status, inCard = false)
    }
}

/** Whether this device's forms remind the athlete of photos with no description (feed/photo-descriptions). */
@Composable
private fun Photos(state: ActivityDefaultsState, modifier: Modifier = Modifier) {
    SettingsGroup(null, modifier) {
        SettingSwitch(
            PhotoDescriptionTexts.setting.string(),
            state.remindToDescribe,
            enabled = true,
            { state.eventSink(ActivityDefaultsEvent.RemindToDescribeChanged(it)) },
            explanation = null,
            note = PhotoDescriptionTexts.settingNote,
        )
    }
}

/** Whether Public activities are shared with other apps as for-my.space records (feed/formy-mirror). */
@Composable
private fun Sharing(state: ActivityDefaultsState, modifier: Modifier = Modifier) {
    SettingsGroup(stringResource(Res.string.settings_sharing_heading), modifier) {
        // One More for both switches (ui/card-pages), before Bring in all.
        AppExplanationGroup {
            SettingSwitch(
                stringResource(Res.string.settings_sharing),
                state.sharingShownOn,
                state.canChangeSharing,
                { state.eventSink(ActivityDefaultsEvent.SharingChanged(it)) },
                SettingsTexts.sharingExplanation,
                SettingsTexts.sharingStatus(state),
            )
            // Deletes made in another app follow here (feed/formy-adoption); on unless turned off.
            SettingSwitch(
                SettingsTexts.followDeletes.string(),
                state.followDeletesShownOn,
                state.canChangeFollowDeletes,
                { state.eventSink(ActivityDefaultsEvent.FollowDeletesChanged(it)) },
                SettingsTexts.followDeletesExplanation,
                SettingsTexts.followDeletesStatus(state),
            )
        }
        // Offered only once the athlete's repo holds a workout another app shared that isn't here yet (feed/formy-adoption).
        if (state.offersBringInAll) {
            PageRow(
                SettingsTexts.bringInAll.string(),
                SettingsTexts.bringInAllLine.string(),
                onClick = { state.eventSink(ActivityDefaultsEvent.BringInAll) },
            )
        }
    }
}

private const val ACTIVITY = "activity"
