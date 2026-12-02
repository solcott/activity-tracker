package io.github.solcott.activitytracker.app.report

import androidx.compose.runtime.Composable
import com.slack.circuit.subcircuit.SubCircuitContent
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState

/** A host's [Reporting]: the report sheet while it's open, and the usual Block confirmation once its offer is taken. */
@Composable
fun ReportingHost(reporting: Reporting) {
    reporting.sheet?.let { sheet ->
        AppBottomSheet(
            onDismiss = { reporting.eventSink(ReportingEvent.Sheet(ReportOuterEvent.Closed)) },
            sheetState = rememberAppSheetState(),
        ) {
            SubCircuitContent(sheet, outerEventSink = { reporting.eventSink(ReportingEvent.Sheet(it)) })
        }
    }
    reporting.confirmBlock?.let { offer ->
        BlockConfirmDialog(
            title = ReportTexts.blockConfirmTitle(offer),
            onBlock = { reporting.eventSink(ReportingEvent.ConfirmBlock(true)) },
            onDismiss = { reporting.eventSink(ReportingEvent.ConfirmBlock(false)) },
        )
    }
}
