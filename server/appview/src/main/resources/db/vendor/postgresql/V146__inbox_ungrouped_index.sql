-- PostgreSQL only (see V6): H2 has no partial indexes. Versions are shared across both folders, so the next migration in either is V147.
--
-- An Inbox reads its comments, texts, follows, approvals and joins newest first and its likes and reposts by what they are on
-- (api/Inbox.kt, graph/inbox-reactions). From inbox_items_newest_idx, the first read walked past every like of an athlete with 50,000.
CREATE INDEX inbox_items_ungrouped_idx ON inbox_items (did, sort_at, uri)
    WHERE text_kind <> 'like' AND text_kind <> 'repost';
