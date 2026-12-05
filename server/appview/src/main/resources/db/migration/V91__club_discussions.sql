-- Club discussions (clubs/club-discussions). Threads members write into their copies of a club's discussion space, indexed only from there:
-- held to the lexicon's limits, dated by when first indexed (day_utc for the daily per-author limit), and dropped with the space. The club's
-- pins, from its own copy of the space only; the latest per subject counts. Comments and likes on threads stay in comments and likes, with
-- the space as their origin. Each writer repo's revision as last read, and the space's writer-set cursor, so a sync reads only the repos
-- that moved.
CREATE TABLE club_threads (
    uri VARCHAR(512) NOT NULL PRIMARY KEY,
    cid VARCHAR(255) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    rkey VARCHAR(512) NOT NULL,
    title TEXT NOT NULL,
    text TEXT,
    facets TEXT,
    images TEXT,
    embed_kind VARCHAR(16),
    embed_uri VARCHAR(512),
    created_at BIGINT NOT NULL,
    indexed_at BIGINT NOT NULL,
    day_utc VARCHAR(10) NOT NULL,
    origin VARCHAR(512) NOT NULL
);
CREATE INDEX club_threads_club_idx ON club_threads (club_did, indexed_at);
CREATE INDEX club_threads_author_day_idx ON club_threads (author_did, club_did, day_utc);
CREATE TABLE club_pins (
    uri VARCHAR(512) NOT NULL PRIMARY KEY,
    club_did VARCHAR(255) NOT NULL,
    subject_uri VARCHAR(512) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    indexed_at BIGINT NOT NULL
);
CREATE INDEX club_pins_club_idx ON club_pins (club_did, subject_uri);
CREATE TABLE club_discussion_writers (
    club_did VARCHAR(255) NOT NULL,
    writer_did VARCHAR(255) NOT NULL,
    rev VARCHAR(32) NOT NULL,
    PRIMARY KEY (club_did, writer_did)
);
ALTER TABLE clubs ADD COLUMN discussion_writers_cursor VARCHAR(64);
CREATE INDEX comments_subject_indexed_idx ON comments (subject_uri, indexed_at);
