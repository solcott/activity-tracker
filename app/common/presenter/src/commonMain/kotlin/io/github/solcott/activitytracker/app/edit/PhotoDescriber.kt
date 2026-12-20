package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.storedAlt
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.textLength
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Whether a form reminds the athlete of photos with no description (feed/photo-descriptions), and how Don't remind me turns that off on
 * this device. [Off] for a form that doesn't remind.
 */
@Stable
class PhotoReminder(val on: Boolean, private val dismiss: () -> Unit) {
    fun dismiss() = dismiss.invoke()

    companion object {
        val Off = PhotoReminder(on = false) {}
    }
}

/** The device's [PhotoReminderSetting], as a form's [PhotoReminder]. */
@Composable
fun rememberPhotoReminder(setting: PhotoReminderSetting): PhotoReminder {
    val on by remember(setting) { setting.enabled }.collectAsState(initial = false)
    val flights = rememberSingleFlight()
    return remember(on, setting) { PhotoReminder(on) { flights.launch(PhotoDescriptionsEvent.DismissReminder) { setting.set(false) } } }
}

/**
 * The description sheet of a form's photos (feed/photo-descriptions): [alts] gives each photo's description in order, and [describe] stores
 * the one Done saves (trimmed; null when blank). The form places [state], which reads the field, so the count follows typing.
 */
@Stable
class PhotoDescriber(private val alts: () -> List<String?>, private val describe: (index: Int, alt: String?) -> Unit) {
    /** The photo whose sheet is open, by index. */
    var editing: Int? by mutableStateOf(null)
        private set

    val field = textFieldStateOf()

    /** The sheet and reminder as the form shows them; Don't remind me goes to [reminder]. */
    fun state(reminder: PhotoReminder): PhotoDescriptions {
        val shown = alts()
        return PhotoDescriptions(
            described = shown.map { !it.isNullOrBlank() }.toImmutableList(),
            editing = editing?.takeIf { it in shown.indices },
            field = field,
            count = length(),
            remindOn = reminder.on,
            eventSink = { onEvent(it, reminder) },
        )
    }

    fun onEvent(event: PhotoDescriptionsEvent, reminder: PhotoReminder = PhotoReminder.Off) {
        when (event) {
            is PhotoDescriptionsEvent.Open -> {
                val shown = alts()
                if (event.index in shown.indices) {
                    field.setTextAndPlaceCursorAtEnd(shown[event.index].orEmpty())
                    editing = event.index
                }
            }
            // Over the limit, Done is held back and the sheet stays open.
            PhotoDescriptionsEvent.Done -> {
                val index = editing
                if (index != null && length() <= PhotoDescriptions.MAX) {
                    if (index in alts().indices) describe(index, storedAlt(field.text.toString()))
                    editing = null
                }
            }
            PhotoDescriptionsEvent.Cancel -> editing = null
            PhotoDescriptionsEvent.DismissReminder -> reminder.dismiss()
        }
    }

    private fun length(): Int = ActivityRecord.textLength(field.text.toString().trim())
}
