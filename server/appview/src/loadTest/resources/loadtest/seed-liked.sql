-- An athlete whose rides are liked 50,000 times, 3,000 of them on the newest, all within the last weeks (graph/inbox-reactions).

-- step: liked rides
CREATE TEMP TABLE lt_liked AS
SELECT * FROM activities WHERE visibility = 'public' AND origin = 'repo' ORDER BY uri LIMIT 501;
CREATE TEMP TABLE lt_liked_n AS SELECT uri, row_number() OVER (ORDER BY uri) - 1 AS n FROM lt_liked;
UPDATE lt_liked l SET author_did = '{{INBOX_LIKED}}',
    uri = 'at://{{INBOX_LIKED}}/app.activitytracker.feed.activity/liked' || (SELECT n FROM lt_liked_n x WHERE x.uri = l.uri);
INSERT INTO activities SELECT * FROM lt_liked;

-- step: likes on them
INSERT INTO likes (uri, author_did, subject_uri, subject_cid, created_at, indexed_at, origin)
SELECT 'at://' || a.did || '/app.activitytracker.feed.like/liked' || r.n || 'x' || g, a.did,
       'at://{{INBOX_LIKED}}/app.activitytracker.feed.activity/liked' || r.n, 'bafyliked',
       {{NOW}} - r.n * 3600000 - g * 1000, {{NOW}} - r.n * 3600000 - g * 1000, 'repo'
FROM generate_series(0, 500) AS r(n)
CROSS JOIN LATERAL generate_series(1, CASE WHEN r.n = 0 THEN 3000 ELSE 94 END) AS g
JOIN (SELECT did, row_number() OVER (ORDER BY did) AS k FROM actors WHERE did <> '{{INBOX_LIKED}}') a ON a.k = 1 + (r.n * 97 + g) % 9000;
ANALYZE likes;
