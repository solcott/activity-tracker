-- The comments, replies and mentions an athlete's Inbox may list (graph/inbox-updates): a row per account a comment is for, written with
-- the comment from its record alone. Whether they may read it is judged on each read (api/Inbox.kt). V140 fills it for comments held
-- before it.
CREATE TABLE inbox_items (
    did VARCHAR(255) NOT NULL,
    uri VARCHAR(512) NOT NULL,
    writer_did VARCHAR(255) NOT NULL,
    sort_at BIGINT NOT NULL,
    mentions BOOLEAN NOT NULL DEFAULT FALSE,
    replies BOOLEAN NOT NULL DEFAULT FALSE,
    own BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (did, uri)
);
CREATE INDEX inbox_items_newest_idx ON inbox_items (did, sort_at, uri);
CREATE INDEX inbox_items_uri_idx ON inbox_items (uri);

-- How far an athlete has read their Inbox (notification.seen, from their self space).
CREATE TABLE inbox_seen (
    did VARCHAR(255) PRIMARY KEY,
    seen_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL
);
