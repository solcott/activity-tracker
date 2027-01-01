package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.data.di.SessionScope

/** The Help page (ui/help): its words are all [HelpTexts]', so it only goes back. */
@CircuitInject(HelpScreen::class, SessionScope::class)
@Composable
fun HelpPresenter(navigator: Navigator): HelpState =
    remember(navigator) {
        HelpState { event ->
            when (event) {
                HelpEvent.Back -> navigator.pop()
            }
        }
    }
