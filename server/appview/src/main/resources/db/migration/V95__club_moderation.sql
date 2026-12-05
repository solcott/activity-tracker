-- Club moderation (clubs/club-moderation). A club's labels: com.atproto.label.record records the club wrote in its own copy of one of its
-- spaces, kept by that record's space and key, naming a record in that same space (repo-style URI, with the space) or, from its members
-- space only, an account (a DID, no space). Honoured only inside the club. Its labeler declaration's value definitions, for each value's
-- severity. Whether a member is banned: a banned role, or the club's account label, which outlives the membership.
CREATE TABLE club_labels (
    space_uri VARCHAR(512) NOT NULL,
    rkey VARCHAR(512) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    subject_uri VARCHAR(512) NOT NULL,
    subject_space VARCHAR(512),
    val VARCHAR(128) NOT NULL,
    cid VARCHAR(255),
    cts BIGINT NOT NULL,
    expires_at BIGINT,
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (space_uri, rkey)
);
CREATE INDEX club_labels_subject_idx ON club_labels (club_did, subject_uri);
CREATE TABLE club_labelers (
    club_did VARCHAR(255) NOT NULL,
    definitions TEXT,
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (club_did)
);
ALTER TABLE club_members ADD COLUMN banned BOOLEAN DEFAULT FALSE NOT NULL;
