-- What an athlete accomplished on each activity (feed/activity-highlights): one row per highlight, derived from the athlete's own best
-- efforts, sends, segment efforts and visits, Only me ones included, and rederived whenever one of those changes. A row holds no tier:
-- it is served only to a viewer who may see the best effort, send, effort or visit it is on, asked of that row when read.
CREATE TABLE activity_highlights (
    activity_uri  VARCHAR(512) NOT NULL,
    kind          VARCHAR(32)  NOT NULL,
    -- The distance in meters, the route's, the segment's or the site's URI.
    subject       VARCHAR(512) NOT NULL,
    author_did    VARCHAR(255) NOT NULL,
    -- A distance PR's time.
    seconds       INTEGER,
    -- A hardest send's place among its activity's ticks.
    tick_index    INTEGER,
    PRIMARY KEY (activity_uri, kind, subject)
);
CREATE INDEX activity_highlights_author_idx ON activity_highlights (author_did, kind, subject);

-- The athletes whose highlights were derived once from all their activities, so the one-time fill skips them.
CREATE TABLE activity_highlights_built (
    did VARCHAR(255) NOT NULL PRIMARY KEY
);
