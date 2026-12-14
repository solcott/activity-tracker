-- Indoor venues (sites/venues): each venue's facilities from its public record, for site search's facilities filter, and the venue an
-- activity's usable segment track starts in, a suggestion served only to the activity's athlete (feed.getActivityVenues). A venue visit is
-- an ordinary site_visits row from the athlete's pick, so site_visits needs no change.
--
-- To roll back: DROP TABLE activity_venue_starts; DROP TABLE site_venue_facilities;

CREATE TABLE site_venue_facilities (
    site_uri VARCHAR(512) NOT NULL,
    facility VARCHAR(32) NOT NULL,
    PRIMARY KEY (site_uri, facility)
);
CREATE INDEX site_venue_facilities_facility ON site_venue_facilities (facility, site_uri);

CREATE TABLE activity_venue_starts (
    activity_uri VARCHAR(512) NOT NULL,
    site_uri VARCHAR(512) NOT NULL,
    track_uri VARCHAR(512) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    PRIMARY KEY (activity_uri)
);
CREATE INDEX activity_venue_starts_track ON activity_venue_starts (track_uri);
CREATE INDEX activity_venue_starts_author ON activity_venue_starts (author_did);
