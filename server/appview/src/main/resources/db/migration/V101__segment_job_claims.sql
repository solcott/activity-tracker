-- Segment jobs are claimed before they run (dev/segment-job-claims): the runner holding a job and when its lease runs out. A job whose
-- lease has passed (or that has none) may be claimed; re-enqueueing a held job leaves its claim, so it waits for the run to end.
ALTER TABLE segment_match_jobs ADD COLUMN claimed_by VARCHAR(64) NULL;
ALTER TABLE segment_match_jobs ADD COLUMN lease_until BIGINT NULL;
