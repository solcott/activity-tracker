package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.data.di.SessionScope

/** Every report on a crag or water spot (sites/crags), drawn as a segment's. */
@CircuitInject(SiteReportsScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun SiteReportsUi(state: TrailReportsState, modifier: Modifier = Modifier) = TrailReportsUi(state, modifier)

/** Those reports' photos full screen, drawn as a segment's. */
@CircuitInject(SiteReportPhotosScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun SiteReportPhotosUi(state: TrailPhotosState, modifier: Modifier = Modifier) = TrailPhotosUi(state, modifier)
