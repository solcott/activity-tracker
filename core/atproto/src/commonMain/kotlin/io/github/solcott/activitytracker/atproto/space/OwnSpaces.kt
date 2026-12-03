package io.github.solcott.activitytracker.atproto.space

import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpacePolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.serialization.json.JsonElement

/**
 * The calls an account makes with its own session at its own host ([pds]): its spaces, and its records in any space, its own or one it may
 * write to (an invitee's inbox). Needs no space credential, so it serves an account's session as a club ([SpaceClient] wraps it for the
 * athlete, adding member reads).
 */
class OwnSpaces(val did: Did, private val pds: XrpcClient) {
    /** Creates one of [did]'s spaces governed by [policy], or reports that it already exists, so callers can create spaces lazily. */
    suspend fun createSpace(type: String, skey: String, policy: SpacePolicy): CreateSpaceResult =
        try {
            CreateSpaceResult.Created(pds.procedure(Space.CreateSpace.method, Space.CreateSpace.Input(type, skey, policy)).space)
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.SPACE_ALREADY_EXISTS) throw e
            CreateSpaceResult.AlreadyExists(SpaceUri.of(did, type, skey))
        }

    /** [did]'s space at [space] and its policy, or null if there is none. */
    suspend fun getSpace(space: SpaceUri): Space.GetSpace.Output? =
        try {
            pds.query(Space.GetSpace.method, Space.GetSpace.Params(space))
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.SPACE_NOT_FOUND) throw e
            null
        }

    /**
     * Replaces the policy of [did]'s space at [space] with [policy], wholesale: fields left out take their defaults. A policy of another
     * type discards the old one's state, such as a member list.
     */
    suspend fun updateSpace(space: SpaceUri, policy: SpacePolicy) {
        pds.procedure(Space.UpdateSpace.method, Space.UpdateSpace.Input(space, policy))
    }

    /** [did]'s own record [collection]/[rkey] in [space], or null when there's none. */
    suspend fun getRecord(space: SpaceUri, collection: String, rkey: String): Space.GetRecord.Output? =
        try {
            pds.query(Space.GetRecord.method, Space.GetRecord.Params(space, did, collection, rkey))
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.RECORD_NOT_FOUND) throw e
            null
        }

    /** Writes [record] to [did]'s repo in [space]. Idempotent: the same put twice leaves one record. */
    suspend fun putRecord(space: SpaceUri, collection: String, rkey: String, record: JsonElement): Space.PutRecord.Output =
        pds.procedure(Space.PutRecord.method, Space.PutRecord.Input(space, did, collection, rkey, record))

    suspend fun deleteRecord(space: SpaceUri, collection: String, rkey: String) {
        pds.procedure(Space.DeleteRecord.method, Space.DeleteRecord.Input(space, did, collection, rkey))
    }
}
