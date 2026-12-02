package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** The test tags of the batch form's parts. */
object ImportBatchTags {
    const val BEFORE_SAVE = "import_before_save"
    const val SAVE_BAR = "import_save_bar"

    fun decision(index: Int) = "import_decision_$index"
}
