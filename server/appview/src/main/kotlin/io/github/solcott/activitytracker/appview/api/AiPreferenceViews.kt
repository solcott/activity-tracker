package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.AiPreferences
import io.github.solcott.activitytracker.lexicon.Did
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Whether [did] allows [use] of their records in [collection] (privacy/ai-preference): the record scoped to that collection when one
 * declares the use, else the account-wide `self` record's, else null (no preference). Among several records of one scope (another app may
 * write its own), the latest `updatedAt` wins. Nothing serves it yet; the AppView's AI features ask it before reading an athlete's data.
 */
fun JdbcTransaction.effectiveAiPreference(did: Did, collection: String, use: AiUse): Boolean? {
    val rows =
        AiPreferences.select(AiPreferences.scope, use.column)
            .where {
                (AiPreferences.did eq did.value) and
                    (AiPreferences.scope inList listOf(collection, AiPreferences.SELF_SCOPE)) and
                    use.column.isNotNull()
            }
            .orderBy(AiPreferences.updatedAt to SortOrder.DESC, AiPreferences.uri to SortOrder.ASC)
            .map { it[AiPreferences.scope] to it[use.column] }
    return (rows.firstOrNull { it.first == collection } ?: rows.firstOrNull())?.second
}
