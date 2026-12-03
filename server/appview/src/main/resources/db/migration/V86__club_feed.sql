-- Club feeds (clubs/club-feed). Each activity's clubsHidden, from its record; and an athlete's club feed choices (actor.clubPrefs),
-- indexed from their self space only: the clubs whose feeds show none of their activities. Never served; read only to leave activities out
-- of club feeds.
ALTER TABLE activities ADD COLUMN clubs_hidden BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE club_prefs (
    did VARCHAR(255) NOT NULL PRIMARY KEY,
    updated_at BIGINT NOT NULL
);
CREATE TABLE club_prefs_hidden (
    did VARCHAR(255) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    PRIMARY KEY (did, club_did)
);
CREATE INDEX club_prefs_hidden_club_idx ON club_prefs_hidden (club_did);
