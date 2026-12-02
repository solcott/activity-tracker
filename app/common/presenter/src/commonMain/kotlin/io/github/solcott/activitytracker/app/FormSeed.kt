package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.uistate.ContentState

/**
 * The first value [content] loads, kept while the screen is, after [fill] has filled a form from it (ui/content-loading): null until then.
 * Later loads change neither it nor the form. [content]'s phase for the UI is [formContent] with `seeded` while this isn't null.
 *
 * A form whose every field is saveable ([formIsSaveable]) outlives the process while the seed doesn't: a saved bit then remembers it was
 * filled, so the seed is taken again without [fill] running over what the athlete typed. A form holding retained state, which the process
 * takes with it, leaves it false and is filled again.
 */
@Composable
fun <T : Any> rememberFormSeed(content: ContentState<T?>, formIsSaveable: Boolean = false, fill: (T) -> Unit): T? {
    var seed by rememberRetained { mutableStateOf<T?>(null) }
    var filled by rememberSaveable { mutableStateOf(false) }
    val data = content.data
    SideEffect(data) {
        if (seed == null && data != null) {
            if (!(formIsSaveable && filled)) fill(data)
            filled = true
            seed = data
        }
    }
    return seed
}
