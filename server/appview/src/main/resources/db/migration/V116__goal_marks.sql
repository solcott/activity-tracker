-- What mark goals count (goals/goal-marks). Progress is counted live per viewer from these, never stored.
--
-- An activity's best times over the standard distances, from its record (listed_in 'record') or a details record (listed_in 'details'),
-- by the origin it came from and served at that origin's tier: a run whose Pace/Speed is narrower than the run keeps its rows at the
-- narrower tier only. Replaced on each upsert of the record listing them, and dropped with it.
CREATE TABLE activity_best_efforts (
    activity_uri  VARCHAR(512) NOT NULL,
    origin        VARCHAR(512) NOT NULL,
    listed_in     VARCHAR(16)  NOT NULL,
    distance_m    INTEGER      NOT NULL,
    seconds       INTEGER      NOT NULL,
    author_did    VARCHAR(255) NOT NULL,
    visibility    VARCHAR(16)  NOT NULL,
    PRIMARY KEY (activity_uri, origin, listed_in, distance_m)
);
CREATE INDEX activity_best_efforts_author_idx ON activity_best_efforts (author_did, distance_m);

-- An athlete's FTP history: from their public profile's training (origin 'repo') and from each tier space's actor.privateDetails, its
-- FTP entries alone (history entries for no sport or cycling, and the current value). Nothing else of the private details is kept.
-- Replaced whole per origin, dropped with the record and when the space stops being readable.
CREATE TABLE athlete_ftp (
    author_did    VARCHAR(255) NOT NULL,
    origin        VARCHAR(512) NOT NULL,
    sort_index    INTEGER      NOT NULL,
    watts         INTEGER      NOT NULL,
    set_at        BIGINT       NOT NULL,
    visibility    VARCHAR(16)  NOT NULL,
    PRIMARY KEY (author_did, origin, sort_index)
);

-- A met mark goal's subject (segmentTime or distanceTime), served on goalMet as its kind, measure and period are: never its segment,
-- distance or target.
ALTER TABLE goal_met_marks ADD COLUMN goal_subject VARCHAR(32);
