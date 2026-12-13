package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Table

// Outside verifications and reserved names (identity/outside-verifications, identity/reserved-names, V119). Verification records are
// public; the rest is operator data.

/** The outside verifiers whose verifications count, in the operator's [position] order, each shown by the operator's [shownName]. */
object TrustedVerifiers : Table("trusted_verifiers") {
    val did = varchar("did", 255)
    val shownName = varchar("shown_name", 640)
    val position = integer("sort_order")
    val addedBy = varchar("added_by", 255)
    val addedAt = long("added_at")
    override val primaryKey = PrimaryKey(did)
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

/** A reservation's owners: a DID ([KIND_DID]) or a domain ([KIND_DOMAIN]). */
object NameReservationOwners : Table("name_reservation_owners") {
    val reservationId = long("reservation_id")
    val kind = varchar("kind", 8)
    val owner = varchar("owner", 255)
    override val primaryKey = PrimaryKey(reservationId, kind, owner)

    const val KIND_DID = "did"
    const val KIND_DOMAIN = "domain"
}
