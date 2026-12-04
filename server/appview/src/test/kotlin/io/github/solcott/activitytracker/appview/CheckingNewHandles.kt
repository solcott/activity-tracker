package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.Indexer

/**
 * Checks each new account's handle as soon as its first record is indexed, through [Indexer.recheckHandle], as the handle sweep does
 * shortly after in the running AppView (identity/outbound-requests). For tests that read handles back through views; the identity tests
 * (`HandleSweepTest`, `HandleVerificationTest`) run `HandleSweep` instead.
 */
fun Indexer.checkingNewHandles(): Indexer = apply { identityChanges.onHandleDue { recheckHandle(it) } }
