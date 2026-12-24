-- After the posts are indexed: reposts of public posts, then the staging tables go and the planner gets fresh statistics.

-- step: reposts
INSERT INTO reposts (uri, author_did, subject_uri, subject_cid, created_at, sort_at, indexed_at, origin)
SELECT pg_temp.uri(r, 'app.activitytracker.feed.repost', pg_temp.tid((p.created_at + 3600000) * 1024 + r % 1024)),
       pg_temp.did(r), p.uri, p.cid, p.created_at + 3600000, p.created_at + 3600000, p.created_at + 3602000, 'repo'
FROM (SELECT uri, cid, created_at, 1 + floor(random() * {{ATHLETES}})::int AS r
      FROM posts WHERE visibility = 'public' ORDER BY random() LIMIT {{POSTS}} * 2 / 3) p
ON CONFLICT DO NOTHING;

-- step: inbox
UPDATE actors SET mention_policy = 'public' WHERE did = '{{INBOX_UNREADABLE}}';
INSERT INTO inbox_items (did, uri, writer_did, sort_at, mentions)
SELECT '{{INBOX_REFUSED}}', uri, author_did, indexed_at, TRUE FROM comments WHERE author_did <> '{{INBOX_REFUSED}}' ORDER BY random() LIMIT 50000
ON CONFLICT DO NOTHING;
INSERT INTO inbox_items (did, uri, writer_did, sort_at, mentions)
SELECT '{{INBOX_UNREADABLE}}', c.uri, c.author_did, c.indexed_at, TRUE
FROM comments c JOIN activities a ON a.uri = c.subject_uri
WHERE a.visibility <> 'public' AND c.author_did <> '{{INBOX_UNREADABLE}}' ORDER BY random() LIMIT 50000
ON CONFLICT DO NOTHING;
-- Comments and other texts in one Inbox, each half of it: descriptions at every tier that name the athlete, and every post.
UPDATE actors SET mention_policy = 'public' WHERE did = '{{INBOX_TEXTS}}';
INSERT INTO inbox_items (did, uri, writer_did, sort_at, mentions)
SELECT '{{INBOX_TEXTS}}', uri, author_did, indexed_at, TRUE FROM comments WHERE author_did <> '{{INBOX_TEXTS}}' ORDER BY random() LIMIT 25000
ON CONFLICT DO NOTHING;
INSERT INTO inbox_items (did, uri, text_kind, writer_did, sort_at, mentions)
SELECT '{{INBOX_TEXTS}}', uri, 'post', author_did, indexed_at, TRUE FROM posts WHERE author_did <> '{{INBOX_TEXTS}}' LIMIT 5000
ON CONFLICT DO NOTHING;
INSERT INTO inbox_items (did, uri, text_kind, writer_did, sort_at, mentions)
SELECT '{{INBOX_TEXTS}}', uri, 'activity', author_did, indexed_at, TRUE
FROM activities WHERE author_did <> '{{INBOX_TEXTS}}' ORDER BY random() LIMIT 25000 - (
    SELECT count(*) FROM inbox_items WHERE did = '{{INBOX_TEXTS}}' AND text_kind = 'post')
ON CONFLICT DO NOTHING;
UPDATE activities a
SET record = (a.record::jsonb || jsonb_build_object('description', '@someone came along', 'descriptionFacets', jsonb_build_array(
    jsonb_build_object('index', jsonb_build_object('byteStart', 0, 'byteEnd', 8), 'features', jsonb_build_array(
        jsonb_build_object('$type', 'app.bsky.richtext.facet#mention', 'did', '{{INBOX_TEXTS}}'))))))::text
FROM inbox_items i WHERE i.did = '{{INBOX_TEXTS}}' AND i.text_kind = 'activity' AND i.uri = a.uri;

-- step: cleanup
DROP TABLE IF EXISTS lt_f, lt_fr, lt_fc, lt_share, lt_roots, lt_seg, lt_segn, lt_eff_act, lt_eff, lt_act;
DELETE FROM segment_match_jobs;

-- step: analyze
VACUUM ANALYZE;
