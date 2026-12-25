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

-- step: mentions in clubs
-- The first club grows to 5,000 members, and fifteen more of 300 are made. One athlete, who lets only mutuals mention them, is in twenty
-- clubs, with 50,000 rows from their threads: a quarter of the writers aren't in the club.
INSERT INTO club_members (club_did, member_did, roles, has_membership, confirmed, joined_at, updated_at)
SELECT 'did:plc:ltcluba', pg_temp.did(i), CASE WHEN i % 1000 = 0 THEN '["moderator"]' ELSE '["member"]' END, true, true, {{NOW}}, {{NOW}}
FROM generate_series(1, least({{ATHLETES}}, 5000)) i ON CONFLICT DO NOTHING;
INSERT INTO clubs (did, handle, display_name, search_name, description, join_policy, meta_public, members_shown, unlisted, kind, access,
                   created_at, updated_at)
SELECT 'did:plc:ltclub' || chr(96 + c), 'club' || c || '.clubs.test', 'Club ' || c, 'club ' || c, 'A load-test club', 'open', true, true, false,
       'club', 'full', {{NOW}}, {{NOW}}
FROM generate_series(6, 20) c;
INSERT INTO club_members (club_did, member_did, roles, has_membership, confirmed, joined_at, updated_at)
SELECT 'did:plc:ltclub' || chr(96 + c), pg_temp.did(1 + (c * 311 + k * 17) % {{ATHLETES}}), '["member"]', true, true, {{NOW}}, {{NOW}}
FROM generate_series(6, 20) c, generate_series(1, 300) k ON CONFLICT DO NOTHING;
INSERT INTO club_members (club_did, member_did, roles, has_membership, confirmed, joined_at, updated_at)
SELECT did, '{{INBOX_CLUBS}}', '["member"]', true, true, {{NOW}}, {{NOW}} FROM clubs ON CONFLICT DO NOTHING;
INSERT INTO club_threads (uri, cid, club_did, author_did, rkey, title, text, facets, created_at, indexed_at, day_utc, origin)
SELECT 'at://' || writer || '/app.activitytracker.club.thread/' || pg_temp.tid(1700000000000000 + n), 'bafyreiloadtest', club, writer,
       pg_temp.tid(1700000000000000 + n), 'Thread ' || n, '@someone can you lead?',
       '[{"index":{"byteStart":0,"byteEnd":8},"features":[{"$type":"app.bsky.richtext.facet#mention","did":"{{INBOX_CLUBS}}"}]}]',
       {{NOW}} - n::bigint * 60000, {{NOW}} - n::bigint * 60000, '2026-01-01', 'at:space/' || club || '/app.activitytracker.space.clubDiscussion/self'
FROM (SELECT n, 'did:plc:ltclub' || chr(97 + n % 20) AS club,
             CASE WHEN n % 4 = 0 THEN pg_temp.did(5001 + n % 4000)
                  WHEN n % 20 < 5 THEN pg_temp.did(1 + n % 4000)
                  ELSE pg_temp.did(1 + ((n % 20 + 1) * 311 + (1 + n % 299) * 17) % {{ATHLETES}}) END AS writer
      FROM generate_series(1, 50000) n) t
WHERE writer <> '{{INBOX_CLUBS}}';
INSERT INTO inbox_items (did, uri, text_kind, writer_did, club_did, sort_at, mentions)
SELECT '{{INBOX_CLUBS}}', uri, 'thread', author_did, club_did, indexed_at, TRUE FROM club_threads;
-- A thread of the first club with 50 comments, each naming another member.
INSERT INTO comments (uri, cid, author_did, subject_uri, text, created_at, indexed_at, thread_uri, origin, facets)
SELECT c.uri, 'bafyreiloadtest', pg_temp.did(c.n), t.uri, '@someone I am in', {{NOW}} + c.n, {{NOW}} + c.n, c.uri, t.origin,
       '[{"index":{"byteStart":0,"byteEnd":8},"features":[{"$type":"app.bsky.richtext.facet#mention","did":"' || pg_temp.did(c.n + 60) || '"}]}]'
FROM (SELECT uri, origin FROM club_threads WHERE club_did = 'did:plc:ltcluba' ORDER BY indexed_at DESC, uri LIMIT 1) t,
     (SELECT n, pg_temp.uri(n, 'app.activitytracker.feed.comment', pg_temp.tid(1800000000000000 + n)) AS uri FROM generate_series(1, 50) n) c;

-- step: cleanup
DROP TABLE IF EXISTS lt_f, lt_fr, lt_fc, lt_share, lt_roots, lt_seg, lt_segn, lt_eff_act, lt_eff, lt_act;
DELETE FROM segment_match_jobs;

-- step: analyze
VACUUM ANALYZE;
