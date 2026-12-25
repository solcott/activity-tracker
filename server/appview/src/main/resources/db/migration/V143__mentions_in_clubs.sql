-- The mentions in a club's description (clubs/club-records), from its club.profile: facets as a JSON array, null for none, and the
-- SHA-256 of the description they belong to. Compared when served, since the description is another record's.
ALTER TABLE clubs ADD COLUMN description_facets TEXT;
ALTER TABLE clubs ADD COLUMN description_sha256 VARCHAR(64);

-- When the club's profile says it was made, null while none is held. A club held before this counts as one whose profile is.
ALTER TABLE clubs ADD COLUMN profile_created_at BIGINT;
UPDATE clubs SET profile_created_at = created_at;

-- The club whose thread, comment on a thread, or description an Inbox row is about (graph/inbox-updates); null for any other text.
ALTER TABLE inbox_items ADD COLUMN club_did VARCHAR(255);
UPDATE inbox_items SET club_did = (
    SELECT t.club_did FROM comments c JOIN club_threads t ON t.uri = c.subject_uri WHERE c.uri = inbox_items.uri
) WHERE uri IN (SELECT c.uri FROM comments c JOIN club_threads t ON t.uri = c.subject_uri);
