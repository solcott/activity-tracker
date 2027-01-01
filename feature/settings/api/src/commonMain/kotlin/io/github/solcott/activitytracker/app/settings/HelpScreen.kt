package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Short answers to what athletes ask most (ui/help): a page of Settings, and desktop's Help menu. Nothing on it is loaded or saved. */
@CircuitSerializable(SessionScope::class) data object HelpScreen : SettingsPage

@Immutable data class HelpState(val eventSink: (HelpEvent) -> Unit = {}) : CircuitUiState

sealed interface HelpEvent {
    data object Back : HelpEvent
}

/** One question on the Help page, opening to its [answer] in place; [key] names it. */
@Immutable data class HelpTopic(val key: String, val question: AppText, val answer: AppText)

/** What Settings → Help says (ui/help). */
object HelpTexts {
    val title: AppText = AppText.named("settings_help")

    /** The questions, in order. */
    val topics: ImmutableList<HelpTopic> =
        listOf("audience", "details", "home", "upload", "add", "account", "training")
            .map { HelpTopic(it, AppText.named("help_${it}_question"), AppText.named("help_${it}_answer")) }
            .toImmutableList()
}
