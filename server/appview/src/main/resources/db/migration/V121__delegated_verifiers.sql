-- Delegated verifiers (clubs/delegated-verification): organizations' public vouches for other organizations, and the operator's scope for
-- each trusted verifier's vouches.
--
-- To roll back: DROP TABLE vouch_may_vouch; DROP TABLE vouches; DROP TABLE trusted_verifier_kinds;
-- ALTER TABLE trusted_verifiers DROP COLUMN counts_outside; ALTER TABLE trusted_verifiers DROP COLUMN vouch_depth;
-- ALTER TABLE trusted_verifiers DROP COLUMN vouch_boundary; ALTER TABLE trusted_verifiers DROP COLUMN vouch_boundary_name;
-- ALTER TABLE trusted_verifiers DROP COLUMN vouch_min_lat; ALTER TABLE trusted_verifiers DROP COLUMN vouch_min_lng;
-- ALTER TABLE trusted_verifiers DROP COLUMN vouch_max_lat; ALTER TABLE trusted_verifiers DROP COLUMN vouch_max_lng;
-- DELETE FROM name_reservation_owners WHERE kind = 'verifier';

-- Operator data: whether a trusted verifier's app.bsky.graph.verification records count (true for every row D2 added), and whether its
-- vouches do: vouch_depth null when they don't, else how many levels down they may delegate (0 or 1). Its region, when it has one, is a
-- GeoJSON boundary picked from boundary_candidates, with its name and its bounding box in 1e-7 degrees.
ALTER TABLE trusted_verifiers ADD COLUMN counts_outside BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE trusted_verifiers ADD COLUMN vouch_depth INT;
ALTER TABLE trusted_verifiers ADD COLUMN vouch_boundary TEXT;
ALTER TABLE trusted_verifiers ADD COLUMN vouch_boundary_name VARCHAR(1000);
ALTER TABLE trusted_verifiers ADD COLUMN vouch_min_lat INT;
ALTER TABLE trusted_verifiers ADD COLUMN vouch_min_lng INT;
ALTER TABLE trusted_verifiers ADD COLUMN vouch_max_lat INT;
ALTER TABLE trusted_verifiers ADD COLUMN vouch_max_lng INT;

-- Operator data: the organization kinds a trusted verifier's vouches may cover.
CREATE TABLE trusted_verifier_kinds (
    did VARCHAR(255) NOT NULL,
    kind VARCHAR(64) NOT NULL,
    PRIMARY KEY (did, kind)
);

-- Public actor.vouch records, kept only from authors that were organizations when they arrived, keyed by author and subject (the record
-- key is the subject's DID). Whether one counts is decided when read.
CREATE TABLE vouches (
    author_did VARCHAR(255) NOT NULL,
    subject_did VARCHAR(255) NOT NULL,
    handle VARCHAR(255) NOT NULL,
    display_name VARCHAR(640) NOT NULL,
    kind VARCHAR(64) NOT NULL,
    relation VARCHAR(64) NOT NULL,
    created_at BIGINT NOT NULL,
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (author_did, subject_did)
);
CREATE INDEX vouches_subject_idx ON vouches (subject_did);

-- A vouch's mayVouch: the kinds its subject may vouch for in turn.
CREATE TABLE vouch_may_vouch (
    author_did VARCHAR(255) NOT NULL,
    subject_did VARCHAR(255) NOT NULL,
    kind VARCHAR(64) NOT NULL,
    PRIMARY KEY (author_did, subject_did, kind)
);

-- name_reservation_owners.kind gains 'verifier' (it fits the column's VARCHAR(8)): a trusted verifier whose counted vouches, direct or
-- through a delegate, make their subject a reservation's owner. No schema change is needed.
