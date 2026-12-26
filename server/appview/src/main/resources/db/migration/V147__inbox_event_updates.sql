-- The last change of a club event that a member going to it is told of in their Inbox (clubs/club-updates): cancelled, moved to another
-- time, or a place that opened for them on its waitlist. A newer change replaces an older one.
CREATE TABLE inbox_event_updates (
    did VARCHAR(255) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    event_rkey VARCHAR(512) NOT NULL,
    event_change VARCHAR(16) NOT NULL,
    sort_at BIGINT NOT NULL,
    PRIMARY KEY (did, club_did, event_rkey)
);
CREATE INDEX inbox_event_updates_event_idx ON inbox_event_updates (club_did, event_rkey);
-- Whether the member was on the event's waitlist when it was last worked out, so a place that opens can be told of.
ALTER TABLE club_rsvps ADD COLUMN waiting BOOLEAN NOT NULL DEFAULT FALSE;
