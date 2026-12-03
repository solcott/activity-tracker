package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.spaceRkeys
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * What [SpaceSyncer] indexes a kind of space with: the collections it keeps, what it holds of each, and how a record, a delete and a drop
 * land. Athletes' spaces go to the [Indexer] ([AthleteSpaces]); clubs' to their own tables ([ClubSpaces]).
 */
interface SpaceIndex {
    /** The collections indexed from [space]; the rest are only folded into its set hash. */
    fun collections(space: SpaceUri): Set<String>

    /** The rkeys of [collection] indexed from [space], which a backfill compares with its listing. */
    fun rkeys(tx: JdbcTransaction, space: SpaceUri, collection: String): Set<String>

    /** A put in [space]'s authority repo, indexed only while the space is still synced. */
    suspend fun write(space: SpaceUri, collection: String, rkey: String, cid: String, record: JsonObject)

    /** A delete in [space]'s authority repo. */
    suspend fun delete(space: SpaceUri, collection: String, rkey: String)

    /** Everything indexed from [space], after it's gone. */
    suspend fun drop(space: SpaceUri)

    /** [space] synced: anything beyond its authority repo, run before the sync is recorded, so a failure here fails the sync. */
    suspend fun synced(space: SpaceUri) {}
}

/** Athletes' tier and interactions spaces, through the [Indexer] (spaces/appview-syncer). */
class AthleteSpaces(private val indexer: Indexer) : SpaceIndex {
    override fun collections(space: SpaceUri) = Indexer.spaceCollections(space.skey)

    override fun rkeys(tx: JdbcTransaction, space: SpaceUri, collection: String) = tx.spaceRkeys(space, collection)

    override suspend fun write(space: SpaceUri, collection: String, rkey: String, cid: String, record: JsonObject) =
        indexer.spaceWrite(space, collection, rkey, cid, record, whileSynced = true)

    override suspend fun delete(space: SpaceUri, collection: String, rkey: String) = indexer.spaceDelete(space, collection, rkey)

    override suspend fun drop(space: SpaceUri) = indexer.dropSpace(space)
}
