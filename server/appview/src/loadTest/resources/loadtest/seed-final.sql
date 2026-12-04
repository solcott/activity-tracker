-- After the posts are indexed: reposts of public posts, then the staging tables go and the planner gets fresh statistics.

-- step: reposts
INSERT INTO reposts (uri, author_did, subject_uri, subject_cid, created_at, sort_at, indexed_at, origin)
SELECT 'at://' || pg_temp.did(r) || '/app.activitytracker.feed.repost/' || pg_temp.tid((p.created_at + 3600000) * 1024 + r % 1024),
       pg_temp.did(r), p.uri, p.cid, p.created_at + 3600000, p.created_at + 3600000, p.created_at + 3602000, 'repo'
FROM (SELECT uri, cid, created_at, 1 + floor(random() * {{ATHLETES}})::int AS r
      FROM posts WHERE visibility = 'public' ORDER BY random() LIMIT {{POSTS}} * 2 / 3) p
ON CONFLICT DO NOTHING;

-- step: cleanup
DROP TABLE IF EXISTS lt_f, lt_fr, lt_fc, lt_share, lt_roots, lt_seg, lt_segn, lt_eff_act, lt_eff, lt_act;
DELETE FROM segment_match_jobs;

-- step: analyze
VACUUM ANALYZE;
