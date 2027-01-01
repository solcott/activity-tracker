-- How space syncs are scheduled (spaces/appview-syncer): spaces a notice made due go before polls, a poll that finds the space's revision
-- unchanged pulls nothing, and quiet spaces are polled less often. Null until the next sync, which pulls and counts the space as active.
ALTER TABLE space_sync ADD COLUMN urgent BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE space_sync ADD COLUMN space_rev VARCHAR(64);
ALTER TABLE space_sync ADD COLUMN pulled_at BIGINT;
ALTER TABLE space_sync ADD COLUMN changed_at BIGINT;
CREATE INDEX space_sync_urgent_due_idx ON space_sync (urgent, next_attempt_at);
