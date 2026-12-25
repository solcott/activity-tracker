-- Mentions in texts other than comments (feed/mentions): each text's facets as a JSON array, null for none. An activity's are in its
-- record. No text held before this has any, so there is nothing to fill in.
ALTER TABLE posts ADD COLUMN facets TEXT;
ALTER TABLE trail_reports ADD COLUMN facets TEXT;
ALTER TABLE site_reports ADD COLUMN facets TEXT;
ALTER TABLE actors ADD COLUMN description_facets TEXT;

-- What kind of text an Inbox row is about (graph/inbox-updates): a comment, or a text that mentions the athlete, whose record uri is.
ALTER TABLE inbox_items ADD COLUMN text_kind VARCHAR(16) NOT NULL DEFAULT 'comment';
