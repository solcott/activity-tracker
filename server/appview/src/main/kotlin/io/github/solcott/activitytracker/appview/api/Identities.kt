package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.inChunks
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/** [dids] as accounts, else as clubs, with their names as written; DIDs indexed as neither are left out. */
internal fun JdbcTransaction.identitiesOf(dids: Collection<String>): List<IdentityOf> {
    val accounts = dids.inChunks { chunk ->
        Actors.select(Actors.did, Actors.handle, Actors.displayName)
            .where { Actors.did inList chunk }
            .map { IdentityOf(it[Actors.did], it[Actors.handle], it[Actors.displayName]) }
    }
    val found = accounts.map { it.did }.toSet()
    val clubs =
        dids
            .filterNot { it in found }
            .inChunks { chunk ->
                Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName)
                    .where { Clubs.did inList chunk }
                    .map { IdentityOf(it[Clubs.did], it[Clubs.handle], it[Clubs.displayName], club = true) }
            }
    return accounts + clubs
}
