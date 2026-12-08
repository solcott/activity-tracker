package io.github.solcott.activitytracker.data

/**
 * The CID of a record this session wrote that the AppView hasn't listed yet: no record may name it by this, so nothing takes a strong ref
 * to it until it's listed.
 */
const val PENDING_CID = "pending"

/** Whether [cid] is [PENDING_CID]: a record written this session that the AppView hasn't listed yet. */
fun isPendingCid(cid: String): Boolean = cid == PENDING_CID
