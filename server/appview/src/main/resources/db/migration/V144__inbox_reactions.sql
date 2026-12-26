-- What people did, beside the texts an Inbox lists (graph/inbox-reactions): text_kind also holds like, repost, follow, approval and join.
-- What was liked or reposted, or the activity that was joined; null for any other row.
ALTER TABLE inbox_items ADD COLUMN subject_uri VARCHAR(512);
-- The post quotes one of the athlete's; it may mention them too.
ALTER TABLE inbox_items ADD COLUMN quotes BOOLEAN NOT NULL DEFAULT FALSE;
-- An athlete's likes and reposts by what they are on, each one's newest first.
CREATE INDEX inbox_items_subject_idx ON inbox_items (did, text_kind, subject_uri, sort_at, uri);
