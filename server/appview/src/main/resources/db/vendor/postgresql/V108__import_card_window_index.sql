-- PostgreSQL only (see V6): H2 has no partial indexes. Versions are shared across both folders, so the next migration in either is V103.
--
-- Each unfiltered timeline page looks for import cards whose latest post time falls in its range (api/ImportCards.kt, cardsBefore):
-- the batches with a backfilled row posted in that range. V49's index leads with the batch, so that read scanned every importer's
-- batches (timeline-p95 D3). Up to 500 follows the window names its authors, and reads one range per author from the first index; above
-- that it names none, and reads the range by post time from the second.
CREATE INDEX activities_backfilled_posted_idx ON activities (author_did, posted_at)
    WHERE import_batch IS NOT NULL AND sort_at < posted_at;
CREATE INDEX activities_backfilled_posted_at_idx ON activities (posted_at)
    WHERE import_batch IS NOT NULL AND sort_at < posted_at;
