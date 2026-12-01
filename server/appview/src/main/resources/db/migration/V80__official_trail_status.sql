-- Official trail status (segments/official-trail-status): land managers' live open/closed field, read from their published layers.

-- The mapped datasets' features each of the segment importer's segments and paths lies along, from its record's `features`.
CREATE TABLE record_features (
    uri VARCHAR(512) NOT NULL,
    feature VARCHAR(128) NOT NULL,
    sort_index INTEGER NOT NULL,
    PRIMARY KEY (uri, feature)
);
CREATE INDEX record_features_feature ON record_features (feature);

-- Each status-bearing dataset the AppView polls: who sets it, how often, when it's next due and when it was last read successfully.
CREATE TABLE official_status_datasets (
    id VARCHAR(64) PRIMARY KEY,
    set_by VARCHAR(1000) NOT NULL,
    interval_ms BIGINT NOT NULL,
    next_due_at BIGINT NOT NULL,
    last_success_at BIGINT,
    failures INTEGER NOT NULL DEFAULT 0
);

-- Each polled feature's current state and when a poll first saw it (null: it was so before the first poll).
CREATE TABLE official_feature_status (
    dataset_id VARCHAR(64) NOT NULL,
    feature_key VARCHAR(128) NOT NULL,
    feature_state VARCHAR(16) NOT NULL,
    since BIGINT,
    seen_at BIGINT NOT NULL,
    PRIMARY KEY (dataset_id, feature_key)
);

-- A staged candidate's mapped features, newline-joined, as the importer staged them.
ALTER TABLE segment_candidates ADD COLUMN features TEXT;
