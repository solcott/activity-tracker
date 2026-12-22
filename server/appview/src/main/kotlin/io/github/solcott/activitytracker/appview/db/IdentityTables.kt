package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Table

// Outside verifications and reserved names (identity/outside-verifications, identity/reserved-names, V119), and vouches and their
// verifiers' scope (clubs/delegated-verification, V121). Verification records are
// public; the rest is operator data.

/** The outside verifiers whose verifications count, in the operator's [position] order, each shown by the operator's [shownName]. */
object TrustedVerifiers : Table("trusted_verifiers") {
    val did = varchar("did", 255)
    val shownName = varchar("shown_name", 640)
    val position = integer("sort_order")
    val addedBy = varchar("added_by", 255)
    val addedAt = long("added_at")
    /** Whether its `app.bsky.graph.verification` records count (V121; true for every verifier trusted before). */
    val countsOutside = bool("counts_outside").default(true)
    /** Null when its vouches don't count, else how many levels down they may delegate: 0 or 1 (clubs/delegated-verification). */
    val vouchDepth = integer("vouch_depth").nullable()
    /** The region its vouches must lie in, as GeoJSON, with its name and bounding box in 1e-7 degrees; null for anywhere. */
    val vouchBoundary = text("vouch_boundary").nullable()
    val vouchBoundaryName = varchar("vouch_boundary_name", 1000).nullable()
    val vouchMinLat = integer("vouch_min_lat").nullable()
    val vouchMinLng = integer("vouch_min_lng").nullable()
    val vouchMaxLat = integer("vouch_max_lat").nullable()
    val vouchMaxLng = integer("vouch_max_lng").nullable()
    override val primaryKey = PrimaryKey(did)
}

/** The organization kinds a trusted verifier's vouches may cover (clubs/delegated-verification, V121). */
object TrustedVerifierKinds : Table("trusted_verifier_kinds") {
    val did = varchar("did", 255)
    val kind = varchar("kind", 64)
    override val primaryKey = PrimaryKey(did, kind)
}

/**
 * Public `actor.vouch` records from authors that were organizations when they arrived (clubs/delegated-verification, V121): the subject as
 * it was vouched for. Keyed by author and subject, the record key being the subject's DID. Whether one counts is decided when read.
 */
object Vouches : Table("vouches") {
    val authorDid = varchar("author_did", 255)
    val subjectDid = varchar("subject_did", 255)
    val handle = varchar("handle", 255)
    val displayName = varchar("display_name", 640)
    val kind = varchar("kind", 64)
    val relation = varchar("relation", 64)
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(authorDid, subjectDid)
}

/** A vouch's `mayVouch`: the kinds its subject may vouch for in turn. */
object VouchMayVouch : Table("vouch_may_vouch") {
    val authorDid = varchar("author_did", 255)
    val subjectDid = varchar("subject_did", 255)
    val kind = varchar("kind", 64)
    override val primaryKey = PrimaryKey(authorDid, subjectDid, kind)
}

/** `app.bsky.graph.verification` records from trusted verifiers, keyed by URI: the subject as it was verified. */
object OutsideVerifications : Table("outside_verifications") {
    val uri = varchar("uri", 512)
    val verifierDid = varchar("verifier_did", 255)
    val subjectDid = varchar("subject_did", 255)
    val handle = varchar("handle", 255)
    val displayName = varchar("display_name", 640)
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/** Reserved organization names as written. Their keys are recomputed when loaded, never stored. */
object NameReservations : Table("name_reservations") {
    val id = long("id").autoIncrement()
    val name = varchar("reserved_name", 640)
    val notes = varchar("notes", 2000).nullable()
    val createdBy = varchar("created_by", 255)
    val createdAt = long("created_at")
    val updatedBy = varchar("updated_by", 255)
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}

/** A reservation's other names, as written. */
object NameReservationVariants : Table("name_reservation_variants") {
    val reservationId = long("reservation_id")
    val name = varchar("variant_name", 640)
    override val primaryKey = PrimaryKey(reservationId, name)
}

/**
 * A reservation's owners: a DID ([KIND_DID]), a domain ([KIND_DOMAIN]), or a trusted verifier ([KIND_VERIFIER]) whose vouches, its
 * delegates' included, make their subjects owners (clubs/delegated-verification).
 */
object NameReservationOwners : Table("name_reservation_owners") {
    val reservationId = long("reservation_id")
    val kind = varchar("kind", 8)
    val owner = varchar("owner", 255)
    override val primaryKey = PrimaryKey(reservationId, kind, owner)

    const val KIND_DID = "did"
    const val KIND_DOMAIN = "domain"
    const val KIND_VERIFIER = "verifier"
}

/**
 * Athletes' `community.lexicon.preference.ai` records (privacy/ai-preference), from repos only and only for known actors
 * (`AiPreferenceIndex`). [scope] is a collection's NSID, or [SELF_SCOPE] for the account-wide default; each use is null where the record
 * declares nothing.
 */
object AiPreferences : Table("ai_preferences") {
    val uri = varchar("uri", 512)
    val did = varchar("did", 255)
    val scope = varchar("scope", 317)
    val training = bool("training").nullable()
    val inference = bool("inference").nullable()
    val syntheticContent = bool("synthetic_content").nullable()
    val embedding = bool("embedding").nullable()
    val updatedAt = long("updated_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)

    /** The [scope] of the account-wide default, the record at rkey `self` with a global scope. */
    const val SELF_SCOPE = "self"
}
