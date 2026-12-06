-- A club's events space is now a community.lexicon.calendar.collection space (clubs/club-events); the retired
-- app.activitytracker.space.clubEvents type is no club space, so nothing would drop what was read from it, and a leftover sync row would
-- be read as an athlete's space. Every event row so far came from the old type: drop them, the old spaces' labels and sync rows. Members'
-- calendar feed tokens stay; they don't depend on the space.
DELETE FROM club_event_activities;
DELETE FROM club_rsvps;
DELETE FROM club_events;
DELETE FROM club_event_writers;
UPDATE clubs SET events_writers_cursor = NULL;
DELETE FROM club_labels WHERE space_uri LIKE '%/app.activitytracker.space.clubEvents/%';
DELETE FROM space_sync WHERE space_uri LIKE '%/app.activitytracker.space.clubEvents/%';
