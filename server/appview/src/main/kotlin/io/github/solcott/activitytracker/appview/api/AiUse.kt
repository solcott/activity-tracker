package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.AiPreferences
import org.jetbrains.exposed.v1.core.Column

/** The four uses a `community.lexicon.preference.ai` record declares (privacy/ai-preference), each a column of [AiPreferences]. */
enum class AiUse(internal val column: Column<Boolean?>) {
    TRAINING(AiPreferences.training),
    INFERENCE(AiPreferences.inference),
    SYNTHETIC_CONTENT(AiPreferences.syntheticContent),
    EMBEDDING(AiPreferences.embedding),
}
