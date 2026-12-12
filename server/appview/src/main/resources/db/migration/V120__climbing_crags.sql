-- Climbing crags (sites/crags, sites/site-conditions).

-- The live crags within 2 km of an activity's usable segment track, with their distance and whether the dwell rule chose it, written by the
-- matcher's track job and served only to the activity's athlete (feed.getActivityCrags). Dropped with the track's other segment use.
CREATE TABLE activity_crags (
    activity_uri VARCHAR(512) NOT NULL,
    site_uri VARCHAR(512) NOT NULL,
    track_uri VARCHAR(512) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    distance_m INTEGER NOT NULL,
    chosen BOOLEAN NOT NULL,
    PRIMARY KEY (activity_uri, site_uri)
);
CREATE INDEX activity_crags_track ON activity_crags (track_uri);
CREATE INDEX activity_crags_author ON activity_crags (author_did);

-- Climbers' public condition reports on crags, from their repos, keyed like trail_reports.
CREATE TABLE site_reports (
    uri VARCHAR(512) PRIMARY KEY,
    cid VARCHAR(255) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    site_uri VARCHAR(512) NOT NULL,
    note TEXT,
    has_conditions BOOLEAN NOT NULL,
    indexed_at BIGINT NOT NULL,
    day_utc VARCHAR(10) NOT NULL
);
CREATE INDEX site_reports_site ON site_reports (site_uri, indexed_at);
CREATE INDEX site_reports_author ON site_reports (author_did, site_uri, day_utc);

-- Each site report's known condition tags.
CREATE TABLE site_report_tags (
    report_uri VARCHAR(512) NOT NULL,
    tag VARCHAR(32) NOT NULL,
    PRIMARY KEY (report_uri, tag)
);

-- Each site report's photos in order, which the media redirect serves while the report and its author are.
CREATE TABLE site_report_blobs (
    report_uri VARCHAR(512) NOT NULL,
    sort_index INTEGER NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    cid VARCHAR(255) NOT NULL,
    mime_type VARCHAR(64) NOT NULL,
    alt TEXT,
    width INTEGER,
    height INTEGER,
    PRIMARY KEY (report_uri, sort_index)
);
CREATE INDEX site_report_blobs_blob ON site_report_blobs (author_did, cid);

-- Each closure dataset's features (siteClosures mappings), polled with geometry: its shape as JSON, rings of [lng, lat] or a point (read as
-- 100 m around it), the bounding box in 1e-7 degrees it may close sites in, its live state when the mapping reads a status
-- field (null for a seasonal mapping) and when a poll first saw it so.
CREATE TABLE site_closure_features (
    dataset_id VARCHAR(64) NOT NULL,
    feature_key VARCHAR(128) NOT NULL,
    geometry TEXT NOT NULL,
    min_lat_e7 INTEGER NOT NULL,
    min_lng_e7 INTEGER NOT NULL,
    max_lat_e7 INTEGER NOT NULL,
    max_lng_e7 INTEGER NOT NULL,
    feature_state VARCHAR(16),
    since BIGINT,
    seen_at BIGINT NOT NULL,
    PRIMARY KEY (dataset_id, feature_key)
);
CREATE INDEX site_closure_features_box ON site_closure_features (min_lat_e7, max_lat_e7);

-- Each closure-bearing dataset the AppView polls (siteClosures mappings): the kind it closes, why and who sets it, a season when it has
-- one, how often it's read, when it's next due and when it was last read successfully.
CREATE TABLE site_closure_datasets (
    id VARCHAR(64) PRIMARY KEY,
    kind VARCHAR(32) NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    set_by VARCHAR(1000) NOT NULL,
    org_did VARCHAR(2048),
    season_from VARCHAR(5),
    season_to VARCHAR(5),
    time_zone VARCHAR(64),
    interval_ms BIGINT NOT NULL,
    next_due_at BIGINT NOT NULL,
    last_success_at BIGINT,
    failures INTEGER NOT NULL DEFAULT 0
);
