-- Races (clubs/race-events, segments/race-boards). A race is a club event whose club.eventDetails carries a race object: its window and
-- its course, read from the club's own copy of its events space with the details. The indexer keeps a race only with a window whose end is
-- after its start and at most 31 days later and a course of 1 to 20 well-formed segment URIs; whether its club is a race organizer and
-- which course segments are live, ranked and of the event's sport group are decided when read, so a club profile, organization record or
-- segment changing needs no reindex. Both tables go with their event's details, the events space and the club.
CREATE TABLE club_event_races (
    event_uri VARCHAR(512) NOT NULL PRIMARY KEY,
    club_did VARCHAR(255) NOT NULL,
    window_start BIGINT NOT NULL,
    window_end BIGINT NOT NULL
);
CREATE INDEX club_event_races_club ON club_event_races (club_did, window_start);

CREATE TABLE club_event_race_course (
    event_uri VARCHAR(512) NOT NULL,
    course_position INTEGER NOT NULL,
    segment_uri VARCHAR(512) NOT NULL,
    PRIMARY KEY (event_uri, course_position)
);

-- Athletes' choices to be shown on a race's results (feed.raceResultsOptIn), indexed from their self space only, one row per record. An
-- athlete is shown while any row names the race. Used only to filter race boards, served only to the athlete as their own choice.
CREATE TABLE race_opt_ins (
    uri VARCHAR(512) NOT NULL PRIMARY KEY,
    origin VARCHAR(512) NOT NULL,
    athlete_did VARCHAR(255) NOT NULL,
    event_uri VARCHAR(512) NOT NULL,
    indexed_at BIGINT NOT NULL
);
CREATE INDEX race_opt_ins_event ON race_opt_ins (event_uri, athlete_did);
CREATE INDEX race_opt_ins_athlete ON race_opt_ins (athlete_did);
