-- Shared activity backfills (feed/formy-activities): formy_backfill_queued_at alone marked an athlete done once their backfill was queued,
-- so a run that failed was never retried. formy_backfilled_at is set only by a run that succeeded, and an athlete without it is queued
-- again an hour after the last time. Null for everyone, so every athlete's backfill runs once more, now also reading actor.profile, which
-- settles has_profile for the accounts V104 took to have one.
ALTER TABLE actors ADD COLUMN formy_backfilled_at BIGINT;
