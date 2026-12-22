-- The first address or place another calendar app set on a club event, as one line (clubs/club-events). Events indexed before this
-- have none until their record is written again or the club's events space is synced afresh.
ALTER TABLE club_events ADD COLUMN meeting_place TEXT;
