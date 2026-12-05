-- Club events (clubs/club-events). Each event of a club's events space, from the club's own copy only: its community calendar event and
-- our details beside it, merged into one row by key (either may be indexed first; only a row with its event is served). Members' RSVPs
-- from their own copies, keyed like the event, with the pace group from their details record and when each first answered Going, which
-- orders the waitlist. The links the AppView derives between an event and attendees' activities, at the activity's partner tier. Each
-- member's private calendar feed token, as its SHA-256 only. Each writer repo's revision as last read, and the space's writer-set cursor.
CREATE TABLE club_events (
    club_did VARCHAR(255) NOT NULL,
    rkey VARCHAR(512) NOT NULL,
    uri VARCHAR(512) NOT NULL,
    cid VARCHAR(255),
    event_name TEXT,
    description TEXT,
    starts_at BIGINT,
    ends_at BIGINT,
    status VARCHAR(128),
    meeting_lat INT,
    meeting_lng INT,
    meeting_name TEXT,
    has_details BOOLEAN DEFAULT FALSE NOT NULL,
    kind VARCHAR(16),
    sport_group VARCHAR(32),
    route_uri VARCHAR(512),
    pace_groups TEXT,
    cap INT,
    time_zone VARCHAR(64),
    series_id VARCHAR(64),
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (club_did, rkey)
);
CREATE UNIQUE INDEX club_events_uri_idx ON club_events (uri);
CREATE INDEX club_events_club_start_idx ON club_events (club_did, starts_at);
CREATE INDEX club_events_start_idx ON club_events (starts_at);
CREATE TABLE club_rsvps (
    club_did VARCHAR(255) NOT NULL,
    event_rkey VARCHAR(512) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    status VARCHAR(128),
    pace_group VARCHAR(64),
    first_going_at BIGINT,
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (club_did, event_rkey, author_did)
);
CREATE INDEX club_rsvps_author_idx ON club_rsvps (author_did, club_did);
CREATE TABLE club_event_activities (
    event_uri VARCHAR(512) NOT NULL,
    activity_uri VARCHAR(512) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    athlete_did VARCHAR(255) NOT NULL,
    visibility VARCHAR(16) NOT NULL,
    linked_at BIGINT NOT NULL,
    PRIMARY KEY (event_uri, activity_uri)
);
CREATE INDEX club_event_activities_activity_idx ON club_event_activities (activity_uri);
CREATE INDEX club_event_activities_athlete_idx ON club_event_activities (athlete_did, club_did);
CREATE TABLE club_calendar_tokens (
    club_did VARCHAR(255) NOT NULL,
    member_did VARCHAR(255) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at BIGINT NOT NULL,
    PRIMARY KEY (club_did, member_did)
);
CREATE UNIQUE INDEX club_calendar_tokens_hash_idx ON club_calendar_tokens (token_hash);
CREATE TABLE club_event_writers (
    club_did VARCHAR(255) NOT NULL,
    writer_did VARCHAR(255) NOT NULL,
    rev VARCHAR(32) NOT NULL,
    PRIMARY KEY (club_did, writer_did)
);
ALTER TABLE clubs ADD COLUMN events_writers_cursor VARCHAR(64);
