-- Following other apps' deletes (feed/formy-adoption). V102 is timeline-p95's.
--
-- One row per rkey whose space.for-my.activity record another app wrote was deleted while an activities row of the same athlete held that
-- rkey: the athlete's client confirms the record is gone from their PDS and deletes the activity. A row goes when the record is written
-- again, when the activity goes, or 30 days after seen_at (epoch ms). Served only to the athlete (feed.getSharedCoreDeletes).
CREATE TABLE formy_core_deletes (
    author_did VARCHAR(255) NOT NULL,
    rkey VARCHAR(512) NOT NULL,
    seen_at BIGINT NOT NULL,
    PRIMARY KEY (author_did, rkey)
);

CREATE INDEX formy_core_deletes_seen_idx ON formy_core_deletes (seen_at);

-- The owner's activity views name another app's record at the same rkey (viewer.sharedCore) by looking it up by activity_uri.
CREATE INDEX formy_activities_activity_uri_idx ON formy_activities (activity_uri);
