-- The efforts segment boards rank (dev/appview-read-path, segments/BoardEfforts.kt): one row per effort that passes every check that is
-- the same for every viewer, derived from segment_efforts, activities, segment_tracks, segment_prefs, actors and labels, and kept current
-- by every writer of those. board is the SegmentBoard type (the e-bike token, or the activity's sport); tier is the narrowest of the
-- effort's and its activity's tiers as a level (0 public, 1 followers, 2 mutuals, 3 only the athlete); withheld_until is null when the
-- effort is served and unhidden to everyone, else when that ends (epoch millis; Long.MAX_VALUE for never). Created empty: the worker fills
-- it at startup.
CREATE TABLE segment_board_efforts (
    id VARCHAR(1100) NOT NULL PRIMARY KEY,
    segment_uri VARCHAR(512) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    activity_uri VARCHAR(512) NOT NULL,
    board VARCHAR(64) NOT NULL,
    elapsed_s BIGINT NOT NULL,
    started_on VARCHAR(10) NOT NULL,
    started_at BIGINT NOT NULL,
    tier SMALLINT NOT NULL,
    withheld_until BIGINT
);
CREATE INDEX segment_board_efforts_elapsed_idx ON segment_board_efforts (segment_uri, board, elapsed_s);
CREATE INDEX segment_board_efforts_started_idx ON segment_board_efforts (segment_uri, board, started_on);
CREATE INDEX segment_board_efforts_activity_idx ON segment_board_efforts (activity_uri);
CREATE INDEX segment_board_efforts_author_idx ON segment_board_efforts (author_did);

-- The trusted labelers segment_board_efforts was last built with: a full rebuild runs at worker startup when they differ.
CREATE TABLE segment_board_builds (
    id INTEGER NOT NULL PRIMARY KEY,
    labelers TEXT NOT NULL,
    built_at BIGINT NOT NULL
);
