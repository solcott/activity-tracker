-- Trail data quality (segments/trail-data-quality).

-- How far a track ran from an imported line, the median over its points along the match, in whole metres; null for athletes' segments and
-- matches from before this. Dropped with the effort or ride, never served.
ALTER TABLE segment_efforts ADD COLUMN fit_m SMALLINT;
ALTER TABLE segment_candidate_riders ADD COLUMN fit_m SMALLINT;

-- The dataset each candidate came from, by candidate id, which is also its published segment's record key. Kept after the candidate leaves
-- staging, so a published segment keeps counting toward its dataset.
CREATE TABLE segment_datasets (
    candidate_id VARCHAR(64) PRIMARY KEY,
    dataset VARCHAR(64) NOT NULL
);

-- Each imported line's fit: the median of its distinct athletes' medians, only from SEGMENT_ACTIVE_ATHLETES athletes. No athlete ids or
-- counts. line_id is a segment's AT-URI or a staged candidate's id.
CREATE TABLE segment_line_fits (
    line_id VARCHAR(512) PRIMARY KEY,
    line_kind VARCHAR(16) NOT NULL,
    dataset VARCHAR(64) NOT NULL,
    fit_m INTEGER NOT NULL
);
CREATE INDEX segment_line_fits_dataset ON segment_line_fits (dataset, fit_m);

-- Lines whose efforts or rides changed, for the matcher to refit.
CREATE TABLE line_fit_refits (
    line_id VARCHAR(512) PRIMARY KEY
);

-- Each dataset's quality as the daily quality job last computed it: no athlete ids or counts.
CREATE TABLE dataset_quality (
    dataset VARCHAR(64) PRIMARY KEY,
    fit_m INTEGER,
    fitted_lines INTEGER NOT NULL,
    unfitted_lines INTEGER NOT NULL,
    corrections TEXT NOT NULL,
    computed_at BIGINT NOT NULL
);

-- Each region's latest import quality report, as the importer sent it (importer.defs#qualityReport, AtJson-encoded).
CREATE TABLE import_quality (
    region VARCHAR(64) PRIMARY KEY,
    revision VARCHAR(64) NOT NULL,
    report TEXT NOT NULL,
    finished_at BIGINT NOT NULL
);
