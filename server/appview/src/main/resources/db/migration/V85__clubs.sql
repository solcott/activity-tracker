-- Clubs (clubs/club-records): Atmosphere groups the AppView reads with its app role. Everything here comes from a club's meta, members
-- and app.activitytracker.space.club spaces, synced like athletes' spaces, or from the club's host; nothing is written back.

-- One row per club the AppView knows of, from its org.atgrp.about and config, its club.profile and its spaces' policies.
CREATE TABLE clubs (
    did VARCHAR(255) PRIMARY KEY,
    handle VARCHAR(255) NOT NULL,
    display_name TEXT,
    -- display_name and handle folded (lower case, no accents) for search.
    search_name TEXT,
    description TEXT,
    avatar_cid VARCHAR(255),
    avatar_mime VARCHAR(64),
    website TEXT,
    -- org.atgrp.config joinPolicy as written; null or unknown is served as invite.
    join_policy VARCHAR(32),
    -- Whether meta and members are publicRead (Public or Unlisted; members shown to anyone).
    meta_public BOOLEAN NOT NULL DEFAULT FALSE,
    members_public BOOLEAN NOT NULL DEFAULT FALSE,
    -- club.profile: unlisted, home, area, cover and kind.
    unlisted BOOLEAN NOT NULL DEFAULT FALSE,
    home_lat INTEGER,
    home_lng INTEGER,
    home_name TEXT,
    area_min_lat INTEGER,
    area_min_lng INTEGER,
    area_max_lat INTEGER,
    area_max_lng INTEGER,
    cover_cid VARCHAR(255),
    cover_mime VARCHAR(64),
    kind VARCHAR(32),
    -- full (the app role), limited (only a public meta) or unavailable.
    access VARCHAR(16) NOT NULL DEFAULT 'unavailable',
    -- The members space's listWriters cursor (a space revision): confirmations are read for writers after it.
    writers_cursor VARCHAR(64),
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL
);
CREATE INDEX clubs_search_name ON clubs (search_name);

-- A club's sports (club.profile sports, clamped), for the sport filter.
CREATE TABLE club_sports (
    club_did VARCHAR(255) NOT NULL,
    sport VARCHAR(64) NOT NULL,
    PRIMARY KEY (club_did, sport)
);
CREATE INDEX club_sports_sport ON club_sports (sport);

-- Each athlete the club wrote a membership for, or who wrote a confirmation in its members space. A member counts only with both.
CREATE TABLE club_members (
    club_did VARCHAR(255) NOT NULL,
    member_did VARCHAR(255) NOT NULL,
    -- The membership's role keys as a JSON array; null while there's no membership.
    roles TEXT,
    has_membership BOOLEAN NOT NULL DEFAULT FALSE,
    confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    -- The member's repo revision the confirmation was last read at (listWriters).
    confirmation_rev VARCHAR(32),
    -- When both first held, epoch millis; null until then.
    joined_at BIGINT,
    updated_at BIGINT NOT NULL,
    PRIMARY KEY (club_did, member_did)
);
CREATE INDEX club_members_member ON club_members (member_did);

-- The club's org.atgrp.role records.
CREATE TABLE club_roles (
    club_did VARCHAR(255) NOT NULL,
    rkey VARCHAR(512) NOT NULL,
    display_name TEXT,
    -- JSON arrays.
    permissions TEXT,
    can_assign TEXT,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (club_did, rkey)
);

-- The club's org.atgrp.rule records.
CREATE TABLE club_rules (
    club_did VARCHAR(255) NOT NULL,
    rkey VARCHAR(512) NOT NULL,
    title TEXT NOT NULL,
    body TEXT NOT NULL,
    ord INTEGER,
    PRIMARY KEY (club_did, rkey)
);
