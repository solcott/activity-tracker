-- Summits and passes (sites/summits). An activity may now reach several sites, one visit per site: site_visits is rebuilt keyed by
-- (activity_uri, site_uri), keeping every row (a dive still has at most one). reached_s is how long into the track a summit or pass was
-- first reached, in whole seconds; null for a dive site's visit, which is by entry. A site's elevation is its record's, in whole metres,
-- kept for summits and passes only.
CREATE TABLE site_visits_by_site (
    activity_uri VARCHAR(512) NOT NULL,
    site_uri VARCHAR(512) NOT NULL,
    track_uri VARCHAR(512) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    visibility VARCHAR(16) NOT NULL,
    started_on VARCHAR(10) NOT NULL,
    min_temperature BIGINT,
    visibility_cm BIGINT,
    max_depth_cm BIGINT,
    dive_tier VARCHAR(16) NOT NULL,
    reached_s BIGINT,
    PRIMARY KEY (activity_uri, site_uri)
);
INSERT INTO site_visits_by_site (
    activity_uri, site_uri, track_uri, author_did, visibility, started_on, min_temperature, visibility_cm, max_depth_cm, dive_tier
)
SELECT activity_uri, site_uri, track_uri, author_did, visibility, started_on, min_temperature, visibility_cm, max_depth_cm, dive_tier
FROM site_visits;
DROP TABLE site_visits;
ALTER TABLE site_visits_by_site RENAME TO site_visits;
CREATE INDEX site_visits_site_idx ON site_visits (site_uri, started_on);
CREATE INDEX site_visits_author_idx ON site_visits (author_did);
CREATE INDEX site_visits_track_idx ON site_visits (track_uri);

ALTER TABLE sites ADD COLUMN elevation_m INTEGER;
