-- Mentions in comments (feed/mentions): a comment's facets as a JSON array, null for none, and whose mentions of an athlete count
-- (graph/mention-policy), null while their profile states no policy.
ALTER TABLE comments ADD COLUMN facets TEXT;
ALTER TABLE actors ADD COLUMN mention_policy VARCHAR(16);
