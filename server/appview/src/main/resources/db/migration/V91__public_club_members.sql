-- Public club members (clubs/club-membership). Atmosphere Groups keep a club's members space members-only (MembersSpaceFixed), so
-- members_public, indexed from that space's publicRead, was always false. A club now shows its members through its profile's
-- membersShown, and each athlete's listedClubs (actor.clubPrefs, from their self space) names the clubs whose non-members may see them.
-- Never served; read only to list members to non-members.
ALTER TABLE clubs ADD COLUMN members_shown BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE clubs DROP COLUMN members_public;
CREATE TABLE club_prefs_listed (
    did VARCHAR(255) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    PRIMARY KEY (did, club_did)
);
CREATE INDEX club_prefs_listed_club_idx ON club_prefs_listed (club_did);
