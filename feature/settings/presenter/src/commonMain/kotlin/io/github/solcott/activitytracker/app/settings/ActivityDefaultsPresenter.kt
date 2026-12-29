package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.SharePrefsRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.coroutines.flow.combine

@CircuitInject(ActivityDefaultsScreen::class, SessionScope::class)
@Composable
fun ActivityDefaultsPresenter(
    navigator: Navigator,
    defaults: ActivityDefaults,
    sharePrefs: SharePrefsRepository,
    activities: ActivityRepository,
    photoReminder: PhotoReminderSetting,
): ActivityDefaultsState {
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val settings = rememberDefaultVisibilitySettings(defaults, flights) { error = it }
    val saveWaiting by
        remember(defaults, sharePrefs) { combine(defaults.waiting, sharePrefs.waiting) { a, b -> a || b } }.collectAsState(false)
    val sharing by remember(sharePrefs) { sharePrefs.current }.collectAsState()
    val remindToDescribe by remember(photoReminder) { photoReminder.enabled }.collectAsState(true)
    // Read again on opening: another device may have changed it.
    val followDeletes by remember(sharePrefs) { sharePrefs.followDeletes }.collectAsState()
    val read =
        rememberSettingsRead(
            settings::read,
            {
                runSuspendCatching { sharePrefs.refresh() }
                runSuspendCatching { sharePrefs.refreshFollowDeletes() }
                !sharePrefs.canUse || (sharePrefs.current.value != null && sharePrefs.followDeletes.value != null)
            },
        )
    // One page of the athlete's shared workouts decides whether Bring in all is offered; a failed read just leaves it out.
    val offersBringInAll = rememberRetainedExtra(activities) { runSuspendCatching { activities.hasSharedToBringIn() }.getOrNull() } ?: false
    return ActivityDefaultsState(
        settings.fields,
        settings.saving,
        error,
        saveWaiting,
        shareWithOtherApps = sharing,
        canUseSharing = sharePrefs.canUse,
        savingSharing = flights.isRunning(SHARING_KEY),
        offersBringInAll = offersBringInAll,
        followDeletes = followDeletes,
        savingFollowDeletes = flights.isRunning(FOLLOW_KEY),
        remindToDescribe = remindToDescribe,
        readError = read.error,
    ) { event ->
        when (event) {
            ActivityDefaultsEvent.Back -> navigator.pop()
            ActivityDefaultsEvent.Retry -> read.retry()
            is ActivityDefaultsEvent.FollowDeletesChanged ->
                if (event.on != followDeletes) {
                    error = null
                    flights.launchAction(FOLLOW_KEY, UiError.Kind.SaveSettings, { error = it }) { sharePrefs.saveFollowDeletes(event.on) }
                }
            // A setting of this device alone, kept on it: nothing to fail but the local database.
            is ActivityDefaultsEvent.RemindToDescribeChanged ->
                flights.launch(REMIND_KEY) { runSuspendCatching { photoReminder.set(event.on) } }
            ActivityDefaultsEvent.BringInAll -> navigator.goTo(ImportActivityScreen(bringInAll = true))
            is ActivityDefaultsEvent.SharingChanged ->
                if (event.on != sharing) {
                    error = null
                    flights.launchAction(SHARING_KEY, UiError.Kind.SaveSettings, { error = it }) { sharePrefs.save(event.on) }
                }
        }
    }
}

private val SHARING_KEY = ActivityDefaultsEvent.SharingChanged::class
private val REMIND_KEY = ActivityDefaultsEvent.RemindToDescribeChanged::class
private val FOLLOW_KEY = ActivityDefaultsEvent.FollowDeletesChanged::class
