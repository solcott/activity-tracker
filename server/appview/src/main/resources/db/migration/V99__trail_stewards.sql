-- Trail stewards (clubs/trail-stewards, segments/trail-updates).
--
-- An organization club's application to look after trails, its club.stewardshipApplication indexed from its club space: one per club,
-- replaced when rewritten (applying again), with the trails it names as a JSON array of AT-URIs and the box it asks for, in 1e-7 degrees.
CREATE TABLE stewardship_applications (
    club_did VARCHAR(255) NOT NULL,
    about TEXT NOT NULL,
    relationship TEXT NOT NULL,
    contact VARCHAR(2000) NOT NULL,
    area_min_lat INTEGER,
    area_min_lng INTEGER,
    area_max_lat INTEGER,
    area_max_lng INTEGER,
    subjects TEXT NOT NULL,
    created_at BIGINT NOT NULL,
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (club_did)
);

-- An operator's decision on a club's application: approved (possibly narrowed to fewer trails or a smaller box), rejected or suspended.
-- Operator data, like segment pins: it outlives the application and the club's spaces. application_indexed_at names the application it
-- decided, so a later one reads as waiting. approved_at is when the club's current run of approval began, which settles which steward a
-- trail two stewardships cover belongs to. domain_failing_since is set by the club handle check while its handle isn't a verified domain
-- of its own, and cleared once it is: approval lapses 7 days after it.
CREATE TABLE stewardships (
    club_did VARCHAR(255) NOT NULL,
    stewardship_state VARCHAR(16) NOT NULL,
    area_min_lat INTEGER,
    area_min_lng INTEGER,
    area_max_lat INTEGER,
    area_max_lng INTEGER,
    application_indexed_at BIGINT NOT NULL,
    decided_at BIGINT NOT NULL,
    decided_by VARCHAR(255) NOT NULL,
    approved_at BIGINT,
    domain_failing_since BIGINT,
    PRIMARY KEY (club_did)
);

-- The paths and segments an approval names.
CREATE TABLE stewardship_subjects (
    club_did VARCHAR(255) NOT NULL,
    subject_uri VARCHAR(512) NOT NULL,
    PRIMARY KEY (club_did, subject_uri)
);
CREATE INDEX stewardship_subjects_subject_idx ON stewardship_subjects (subject_uri);

-- A club's trail updates, from its trails space (repo-style URI). expires_at is the record's expiry capped at 90 days after it was
-- created; indexed_at, kept on a rewrite, dates it.
CREATE TABLE club_trail_updates (
    uri VARCHAR(512) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    status VARCHAR(16),
    reopens_at BIGINT,
    notice TEXT,
    created_at BIGINT NOT NULL,
    expires_at BIGINT NOT NULL,
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (uri)
);
CREATE INDEX club_trail_updates_club_idx ON club_trail_updates (club_did, expires_at);

CREATE TABLE club_trail_update_subjects (
    update_uri VARCHAR(512) NOT NULL,
    subject_uri VARCHAR(512) NOT NULL,
    PRIMARY KEY (update_uri, subject_uri)
);
CREATE INDEX club_trail_update_subjects_subject_idx ON club_trail_update_subjects (subject_uri);

CREATE TABLE club_trail_update_tags (
    update_uri VARCHAR(512) NOT NULL,
    tag VARCHAR(32) NOT NULL,
    PRIMARY KEY (update_uri, tag)
);

-- A notice's photos in order, which /img/club serves from the club's trails space while the update is live.
CREATE TABLE club_trail_update_blobs (
    update_uri VARCHAR(512) NOT NULL,
    sort_index INTEGER NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    cid VARCHAR(255) NOT NULL,
    mime_type VARCHAR(64) NOT NULL,
    alt TEXT,
    width INTEGER,
    height INTEGER,
    PRIMARY KEY (update_uri, sort_index)
);
CREATE INDEX club_trail_update_blobs_cid_idx ON club_trail_update_blobs (club_did, cid);

-- The organization club a trail report was posted for (feed.trailReport#club); shown as the club's only while its author holds owner,
-- admin or steward there.
ALTER TABLE trail_reports ADD COLUMN club_did VARCHAR(255);
