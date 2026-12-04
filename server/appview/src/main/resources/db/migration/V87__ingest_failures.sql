-- Jetstream events the indexer failed on and skipped (admin/ingest-health), one row per subject: a record's AT-URI, or a DID for an
-- account event. Identifiers, the event's time and the recorded error summary only, never the record. Dropped with the account, on an
-- operator's dismissal, and 30 days after the last failure.
CREATE TABLE ingest_failures (
    subject VARCHAR(512) NOT NULL PRIMARY KEY,
    did VARCHAR(255) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    collection VARCHAR(255),
    event_time_us BIGINT NOT NULL,
    attempts INTEGER NOT NULL,
    last_error VARCHAR(500) NOT NULL,
    first_failed_at BIGINT NOT NULL,
    failed_at BIGINT NOT NULL
);
CREATE INDEX ingest_failures_did_idx ON ingest_failures (did);
CREATE INDEX ingest_failures_failed_at_idx ON ingest_failures (failed_at);
