-- Shared activity backfills (feed/formy-activities): a repo whose run always failed was queued again every hour forever. Each queueing now
-- counts an attempt and sets when the next is due, an hour doubling per attempt up to a day; a run that succeeds, or the profile going,
-- resets both. Athletes already queued without success start from no attempts, so each is due once more right away.
ALTER TABLE actors ADD COLUMN formy_backfill_attempts INT NOT NULL DEFAULT 0;
ALTER TABLE actors ADD COLUMN formy_backfill_retry_at BIGINT;
