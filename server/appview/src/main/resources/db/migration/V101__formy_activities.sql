-- Shared activities (feed/formy-activities): other apps' space.for-my.activity records in the repos of athletes with a profile here.
--
-- Whether the account has an app.activitytracker.actor.profile, which shared activities are indexed only for. Every account indexed so far
-- came from records of this app's own collections, written by its users, so each is taken to have one; a profile deleted later clears it.
ALTER TABLE actors ADD COLUMN has_profile BOOLEAN DEFAULT FALSE NOT NULL;
UPDATE actors SET has_profile = TRUE;

-- When the account's existing shared activities were last queued to be read from its repo (a reindex limited to their collection); null
-- until then, and again once its profile is deleted, so a profile that comes back reads them again.
ALTER TABLE actors ADD COLUMN formy_backfill_queued_at BIGINT;

-- The collections a reindex is limited to, comma-separated; null for every indexed collection, as before.
ALTER TABLE repo_reindexes ADD COLUMN collections VARCHAR(512);

-- One row per shared record, from the repo only. record is the record held to its lexicon (FormyRecords.sanitize) as JSON; sport and
-- sub_sport are ours (FormySports). started_at, posted_at, ended_at and sort_at are epoch ms, as for activities (index/FeedPosition).
-- activity_uri is the athlete's own feed.activity URI at the same rkey: while an activities row has it, at any tier, the shared record
-- isn't served (one workout, under one rkey). paired_with is the athlete's own activity the same-workout rules pair it with (FormyMatch),
-- which hides it too; recomputed whenever either side near its start is indexed or deleted.
CREATE TABLE formy_activities (
    uri VARCHAR(512) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    rkey VARCHAR(512) NOT NULL,
    activity_uri VARCHAR(512) NOT NULL,
    cid VARCHAR(255) NOT NULL,
    record TEXT NOT NULL,
    sport VARCHAR(64) NOT NULL,
    sub_sport VARCHAR(64),
    started_at BIGINT NOT NULL,
    day_precision BOOLEAN NOT NULL,
    posted_at BIGINT NOT NULL,
    ended_at BIGINT NOT NULL,
    sort_at BIGINT NOT NULL,
    client_id VARCHAR(2048),
    paired_with VARCHAR(512),
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (uri)
);

CREATE INDEX formy_activities_author_started_idx ON formy_activities (author_did, started_at);
CREATE INDEX formy_activities_author_sort_idx ON formy_activities (author_did, sort_at);
