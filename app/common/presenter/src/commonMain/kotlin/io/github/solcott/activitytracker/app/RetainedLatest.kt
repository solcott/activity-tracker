package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.slack.circuit.retained.rememberRetained

/**
 * `rememberUpdatedState` for a holder that is itself retained: the state is retained with it, so what the holder reads after another page
 * was on top is what the screen passes now, not what it passed before it left.
 */
@Composable fun <T> rememberRetainedLatest(value: T): State<T> = rememberRetained { mutableStateOf(value) }.apply { this.value = value }
