-- Race course grants (clubs/race-events, segments/trail-updates, segments/segment-leaderboards). V130 belongs to another branch.

-- An operator's decision on a race's course grant, keyed by the race's event: one grant per race. Operator data like stewardships: a
-- request on a valid race inserts it waiting, a rewrite changing the window or the course (course_hash) sets it back to waiting, and
-- removing the request, the race or the event deletes it. An approved grant stays while its race exists, since it marks the race's
-- efforts; a rejected or revoked one is pruned 30 days after its window. decided_at and decided_by stay through a return to waiting, so the
-- club sees "Changed · waiting".
CREATE TABLE course_grants (
    event_uri VARCHAR(512) NOT NULL PRIMARY KEY,
    org_did VARCHAR(255) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    grant_state VARCHAR(16) NOT NULL,
    requested_at BIGINT NOT NULL,
    window_start BIGINT NOT NULL,
    window_end BIGINT NOT NULL,
    course_hash VARCHAR(64) NOT NULL,
    decided_at BIGINT,
    decided_by VARCHAR(255)
);
CREATE INDEX course_grants_club ON course_grants (club_did);
CREATE INDEX course_grants_state ON course_grants (grant_state, window_end);

-- The request's text, from the race's club.eventDetails in the club's events space, written for operators and printed only on the admin
-- site. indexed_at moves whenever the request, its window or its course changes, so a decision on a page loaded before is refused.
CREATE TABLE course_grant_requests (
    event_uri VARCHAR(512) NOT NULL PRIMARY KEY,
    contact VARCHAR(3000) NOT NULL,
    about VARCHAR(10000),
    indexed_at BIGINT NOT NULL
);

-- What marks race efforts on the boards: one row per course segment of each race whose course grant is approved and not revoked, still a
-- race and not cancelled, written only by refreshCourseHolds. An effort on the segment starting from starts_at to ends_at (the race window,
-- no grace) is a race effort.
CREATE TABLE course_board_holds (
    event_uri VARCHAR(512) NOT NULL,
    segment_uri VARCHAR(512) NOT NULL,
    starts_at BIGINT NOT NULL,
    ends_at BIGINT NOT NULL,
    PRIMARY KEY (event_uri, segment_uri)
);
CREATE INDEX course_board_holds_segment ON course_board_holds (segment_uri, starts_at);

-- A trail update's schedule: its status applies only from starts_at (absent: when it was indexed) to ends_at (absent: its expiry). Both
-- null for an update without one.
ALTER TABLE club_trail_updates ADD COLUMN starts_at BIGINT;
ALTER TABLE club_trail_updates ADD COLUMN ends_at BIGINT;

-- The narrowest of an effort's activity's tier and its Map, Pace/Speed and Start time categories', written with visibility by the matcher
-- and its tiers jobs: the tier a race effort is known as one at. Null on efforts matched before this, read as Only me.
ALTER TABLE segment_efforts ADD COLUMN race_visibility VARCHAR(16);

-- A board row's race tier: null for an ordinary effort, else the level its race mark and the hidden board apply at.
ALTER TABLE segment_board_efforts ADD COLUMN race_tier SMALLINT;
