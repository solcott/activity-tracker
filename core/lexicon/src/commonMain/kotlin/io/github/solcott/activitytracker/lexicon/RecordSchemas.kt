package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.AppSchemas
import io.github.solcott.activitytracker.lexicon.validation.AtprotoSchemas
import io.github.solcott.activitytracker.lexicon.validation.LexiconSchemas

/**
 * The record validator's schemas for every lexicon the app knows (data/record-validation): the upstream defs `:core-lexicon-atproto`
 * generates and ours, joined, so a record of ours that refers to an upstream def resolves it.
 */
object RecordSchemas {
    val schemas: LexiconSchemas by lazy { AtprotoSchemas.schemas + AppSchemas.schemas }
}
