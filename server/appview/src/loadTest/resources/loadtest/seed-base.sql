-- The load harness's seed, set-based (docs/perf/appview-read-path.md). Run by Seeder on one connection, step by step: each step starts
-- at a step marker line, and {{NAME}} placeholders are replaced first. Rows look as the indexer writes them: repo rows at origin 'repo' and
-- visibility 'public', space-held rows at origin 'at:space/<did>/app.activitytracker.space.athlete/<tier>' and that tier.

-- step: functions
-- Athlete i's DID: did:plc allows only a-z and 2-7, so the zero-padded number's digits are spelled a-j (keeping their order).
CREATE FUNCTION pg_temp.did(i int) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT 'did:plc:lt' || translate(lpad(i::text, 6, '0'), '0123456789', 'abcdefghij') $$;

-- A TID-shaped rkey (13 base32-sortable characters) for n; plain SQL so it's inlined, which is far faster than a loop.
CREATE FUNCTION pg_temp.tid(n bigint) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 60) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 55) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 50) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 45) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 40) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 35) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 30) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 25) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 20) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 15) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 10) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 5) & 31)::int + 1, 1) ||
    substr('234567abcdefghijklmnopqrstuvwxyz', ((n >> 0) & 31)::int + 1, 1) $$;

CREATE FUNCTION pg_temp.iso(ms bigint) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT to_char(to_timestamp(ms / 1000.0) AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"') $$;

CREATE FUNCTION pg_temp.space(i int, skey text) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT 'at:space/' || pg_temp.did(i) || '/app.activitytracker.space.athlete/' || skey $$;

-- Athlete i's record at collection/rkey.
CREATE FUNCTION pg_temp.uri(i int, collection text, rkey text) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT 'at://' || pg_temp.did(i) || '/' || collection || '/' || rkey $$;

-- Where athlete i's row of this tier is stored: the repo when it's public, else their space skey (by default the tier's own).
CREATE FUNCTION pg_temp.origin(i int, tier text, skey text DEFAULT NULL) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT CASE WHEN tier = 'public' THEN 'repo' ELSE pg_temp.space(i, coalesce(skey, tier)) END $$;

-- An activity's sport and tier from a uniform random r: 45/35/7/8/5% run, ride, swim, hike, walk; 70/15/10/5% public, followers,
-- mutuals, Only me.
CREATE FUNCTION pg_temp.sport(r double precision) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT CASE WHEN r < 0.45 THEN 'run' WHEN r < 0.80 THEN 'ride' WHEN r < 0.87 THEN 'swim' WHEN r < 0.95 THEN 'hike' ELSE 'walk' END $$;

CREATE FUNCTION pg_temp.tier(r double precision) RETURNS text LANGUAGE sql IMMUTABLE AS $$
SELECT CASE WHEN r < 0.70 THEN 'public' WHEN r < 0.85 THEN 'followers' WHEN r < 0.95 THEN 'mutuals' ELSE 'self' END $$;

-- An activity's distance in metres at a random plausible speed for its sport. Volatile, and plain SQL so it's inlined: random() runs
-- once per row, in the branch that matches, as it did written out.
CREATE FUNCTION pg_temp.distance(sport text, elapsed bigint) RETURNS bigint LANGUAGE sql VOLATILE AS $$
SELECT (elapsed * 0.9 * CASE sport WHEN 'run' THEN 2.6 + random() * 1.2 WHEN 'ride' THEN 6 + random() * 3
                               WHEN 'swim' THEN 0.6 + random() * 0.3 ELSE 1.1 + random() * 0.4 END)::bigint $$;

-- step: actors
-- Popular athletes are the lowest numbers; 2% of the rest approve followers.
INSERT INTO actors (did, handle, display_name, description, indexed_at, follow_policy, handle_check_due_at, profile_created_at,
                    bsky_blocks_synced_at, sports)
SELECT pg_temp.did(i), 'athlete' || i || '.loadtest.test', 'Athlete ' || i, 'Trains a lot. #' || i,
       {{NOW}} - (random() * 700 * 86400000)::bigint,
       CASE WHEN i > 300 AND random() < 0.02 THEN 'approve' END,
       {{NOW}} + 30 * 86400000::bigint, {{NOW}} - 720 * 86400000::bigint, {{NOW}}, '["run","ride"]'
FROM generate_series(1, {{ATHLETES}}) i;

-- step: follow graph
CREATE UNLOGGED TABLE lt_follow (author int NOT NULL, subject int NOT NULL);
-- The 200 most popular athletes: 5,000 followers for the first, then down to about 2,000, drawn without repeats by a stride coprime
-- with the athlete count.
INSERT INTO lt_follow
SELECT 1 + ((k::bigint * 7919 + j * 104729) % {{ATHLETES}})::int, j
FROM generate_series(1, LEAST(200, {{ATHLETES}} / 10)) j,
     LATERAL generate_series(1, LEAST({{ATHLETES}} - 1, (2000 + 3000 * power((200 - j) / 199.0, 4))::int)) k;
-- Everyone follows a few more at random (log-normal, median 8), and 20 heavy followers follow 2,000 each.
INSERT INTO lt_follow
SELECT i, 1 + floor(random() * {{ATHLETES}})::int
FROM (SELECT i, LEAST(1500, floor(exp(ln(8) + 1.2 * sqrt(-2 * ln(1 - random())) * cos(2 * pi() * random()))))::int AS n
      FROM generate_series(1, {{ATHLETES}}) i) a,
     LATERAL generate_series(1, a.n);
INSERT INTO lt_follow
SELECT h, 1 + ((k::bigint * 6007 + h * 31) % {{ATHLETES}})::int
FROM generate_series({{ATHLETES}} - 999, {{ATHLETES}} - 980) h, generate_series(1, 2000) k;
-- 10 sparse followers follow 200 athletes each from the quiet end (just before the last 1,300, who post least), so their timeline walks
-- far back to fill a page.
INSERT INTO lt_follow
SELECT s, ({{ATHLETES}} - 1300) - ((k::bigint * 37 + s) % LEAST(2000, {{ATHLETES}} / 5))::int
FROM generate_series({{ATHLETES}} - 979, {{ATHLETES}} - 970) s, generate_series(1, 200) k;
-- Popular athletes follow 150 of their followers back, so they have mutuals.
INSERT INTO lt_follow
SELECT subject, author
FROM (SELECT author, subject, row_number() OVER (PARTITION BY subject ORDER BY random()) AS rn
      FROM lt_follow WHERE subject <= 200) f
WHERE rn <= 150;
DELETE FROM lt_follow WHERE author = subject;
-- Sorted, not hashed: at 100,000 athletes a hash aggregate of the unanalysed table spilled for over 15 minutes without finishing.
ANALYZE lt_follow;
SET enable_hashagg = off;
CREATE UNLOGGED TABLE lt_f AS SELECT DISTINCT author, subject FROM lt_follow;
RESET enable_hashagg;
DROP TABLE lt_follow;
ANALYZE lt_f;
INSERT INTO follows (uri, author_did, subject_did, created_at, indexed_at)
SELECT pg_temp.uri(author, 'app.activitytracker.graph.follow', pg_temp.tid(subject::bigint * 1024 + 7)),
       pg_temp.did(author), pg_temp.did(subject), c, c + 2000
FROM (SELECT author, subject, {{NOW}} - (random() * 700 * 86400000)::bigint AS c FROM lt_f) f;
-- An approving athlete has approved 80% of their followers; the rest are pending.
INSERT INTO follow_approvals (uri, author_did, subject_did, created_at, indexed_at)
SELECT 'at://' || a.did || '/app.activitytracker.graph.followApproval/' || f.author_did, a.did, f.author_did, {{NOW}}, {{NOW}}
FROM actors a JOIN follows f ON f.subject_did = a.did
WHERE a.follow_policy = 'approve' AND random() < 0.8;

-- step: blocks and mutes
-- Half in the repo (app.bsky.graph.block), half in the blocker's interactions space (graph.block, rkey = subject); popular athletes are
-- blocked more often. The first 300 athletes block no one and the last 1,000 are left out, so viewers can be picked clear of blocks.
INSERT INTO blocks (uri, origin, author_did, subject_did, created_at, indexed_at)
SELECT CASE WHEN repo THEN pg_temp.uri(a, 'app.bsky.graph.block', pg_temp.tid(b::bigint * 1024 + 3))
            ELSE pg_temp.uri(a, 'app.activitytracker.graph.block', pg_temp.did(b)) END,
       CASE WHEN repo THEN 'repo' ELSE pg_temp.space(a, 'interactions') END,
       pg_temp.did(a), pg_temp.did(b), {{NOW}}, {{NOW}}
FROM (SELECT DISTINCT 301 + floor(random() * ({{ATHLETES}} - 1300))::int AS a,
                      1 + floor(({{ATHLETES}} - 1000) * power(random(), 2))::int AS b,
                      random() < 0.5 AS repo
      FROM generate_series(1, {{BLOCKS}})) x
WHERE a <> b
ON CONFLICT DO NOTHING;
INSERT INTO mutes (uri, origin, author_did, subject_did, created_at, indexed_at)
SELECT pg_temp.uri(a, 'app.activitytracker.graph.mute', pg_temp.did(b)), pg_temp.space(a, 'interactions'),
       pg_temp.did(a), pg_temp.did(b), {{NOW}}, {{NOW}}
FROM (SELECT DISTINCT 301 + floor(random() * ({{ATHLETES}} - 1300))::int AS a, 1 + floor(random() * {{ATHLETES}})::int AS b
      FROM generate_series(1, {{MUTES}})) x
WHERE a <> b
ON CONFLICT DO NOTHING;

-- step: activities
-- Over the last two years, authors skewed toward the popular end (the first athlete posts ~650, the median ~25), 70/15/10/5% public,
-- followers, mutuals, Only me. `batch` is the import batch of the imported history added below.
CREATE UNLOGGED TABLE lt_act AS
SELECT k, author, sport, tier, started, elapsed, created, gain,
       pg_temp.distance(sport, elapsed) AS distance,
       pg_temp.uri(author, 'app.activitytracker.feed.activity', pg_temp.tid(created * 1024000 + k)) AS uri,
       'bafyreiloadtestact' || k AS cid, NULL::text AS batch
FROM (SELECT k, author, sport, tier, started, elapsed, started + elapsed * 1000 + floor(random() * 7200000)::bigint AS created,
             floor(random() * 1200)::bigint AS gain
      FROM (SELECT k,
                   1 + floor({{ATHLETES}} * power(random(), 1.5))::int AS author,
                   pg_temp.sport(r1) AS sport,
                   pg_temp.tier(r2) AS tier,
                   {{NOW}} - floor(random() * 730 * 86400000)::bigint AS started,
                   (1200 + floor(random() * 9000))::bigint AS elapsed
            FROM (SELECT k, random() AS r1, random() AS r2 FROM generate_series(1, {{ACTIVITIES}}) k) r) s) t;
-- Imported history (feed/import-cards): 30 of the popular athletes ranked 101 to 200 and 2% of the others imported in 1 to 3 batches,
-- each saved at once within the last two years, of 50 to 1,500 activities (median about 270) that ended 6 days to 10 years before the
-- save, so every one is backfilled and a batch collapses into an import card. The same sport and tier shares as above.
CREATE UNLOGGED TABLE lt_batch AS
SELECT row_number() OVER ()::int AS b, a.author, n.imported, floor(50 * power(30, random()))::int AS size
FROM (SELECT i AS author FROM generate_series(1, {{ATHLETES}}) i
      WHERE (i BETWEEN 101 AND 200 AND i % 10 < 3) OR (i > 300 AND random() < 0.02)) a,
     LATERAL (SELECT {{NOW}} - floor(random() * 700 * 86400000)::bigint + a.author * 0 AS imported
              FROM generate_series(1, 1 + floor(random() * 3)::int + a.author * 0)) n;
INSERT INTO lt_act (k, author, sport, tier, started, elapsed, created, gain, distance, uri, cid, batch)
SELECT k, author, sport, tier, started, elapsed, created, gain,
       pg_temp.distance(sport, elapsed),
       pg_temp.uri(author, 'app.activitytracker.feed.activity', pg_temp.tid(created * 1024000 + k)),
       'bafyreiloadtestact' || k, pg_temp.tid(imported * 1024 + b)
FROM (SELECT {{ACTIVITIES}} + (row_number() OVER ())::int AS k, b, author, imported, imported + g * 200 AS created,
             pg_temp.sport(r1) AS sport,
             pg_temp.tier(r2) AS tier,
             imported - (6 + floor(random() * 3650)) * 86400000::bigint AS started,
             (1200 + floor(random() * 9000))::bigint AS elapsed, floor(random() * 1200)::bigint AS gain
      FROM (SELECT x.*, g, random() AS r1, random() AS r2 FROM lt_batch x, LATERAL generate_series(1, x.size) g) y) z;
DROP TABLE lt_batch;
CREATE INDEX ON lt_act (author);
CREATE INDEX ON lt_act (k);
ANALYZE lt_act;
INSERT INTO activities (uri, cid, author_did, record, sport, started_at, sort_at, indexed_at, visibility, origin, elapsed_time,
                        moving_time, distance, elevation_gain, elevation_loss, started_on, started_year, posted_at, ended_at,
                        clubs_hidden, stat_sport, import_batch)
SELECT uri, cid, pg_temp.did(author),
       (jsonb_build_object('$type', 'app.activitytracker.feed.activity', 'sport', sport, 'startedAt', pg_temp.iso(started),
                          'elapsedTime', elapsed, 'movingTime', (elapsed * 0.9)::bigint, 'distance', distance, 'elevationGain', gain,
                          'elevationLoss', gain, 'title', initcap(sport) || ' #' || k,
                          'polyline', repeat('_p~iF~ps|U_ulLnnqC_mqNvxq`@', 20), 'createdAt', pg_temp.iso(created))
           || CASE WHEN batch IS NULL THEN '{}'::jsonb ELSE jsonb_build_object('importBatch', batch) END)::text,
       sport, started, LEAST(created, started + elapsed * 1000 + 5 * 86400000::bigint), created + 3000, tier,
       pg_temp.origin(author, tier),
       elapsed, (elapsed * 0.9)::bigint, distance, gain, gain, floor(started / 86400000.0)::bigint,
       extract(year FROM to_timestamp(started / 1000.0) AT TIME ZONE 'UTC')::int, created, started + elapsed * 1000, false,
       CASE sport WHEN 'walk' THEN 'hike' ELSE sport END, batch
FROM lt_act;

-- step: details and streams
-- A narrower heart rate on 30% of activities (a details row in the followers or self space), and streams at the activity's tier on 60%.
INSERT INTO activity_details (uri, origin, cid, author_did, activity_uri, visibility, record, indexed_at)
SELECT replace(uri, 'feed.activity/', 'feed.activityDetails/'), pg_temp.space(author, d_tier), 'bafyreiloadtestdet' || k,
       pg_temp.did(author), uri, d_tier,
       jsonb_build_object('$type', 'app.activitytracker.feed.activityDetails', 'activity', uri, 'avgHeartRate', 120 + k % 50,
                          'maxHeartRate', 170 + k % 20, 'createdAt', pg_temp.iso(created))::text,
       created + 3000
FROM (SELECT *, CASE WHEN tier IN ('public', 'followers') AND random() < 0.5 THEN 'followers' ELSE 'self' END AS d_tier
      FROM lt_act WHERE random() < 0.3) a;
INSERT INTO activity_streams (uri, origin, cid, author_did, activity_uri, visibility, channels, blob_cid, record, indexed_at)
SELECT replace(uri, 'feed.activity/', 'feed.activityStreams/'), pg_temp.origin(author, tier),
       'bafyreiloadteststr' || k, pg_temp.did(author), uri, tier, '["heartRate","altitude","speed"]', 'bafkreiloadtestblob' || k, NULL,
       created + 3000
FROM lt_act WHERE random() < 0.6;

-- step: likes
-- Likers are the author's followers (so a Followers activity's likes count), more for popular authors: each activity draws a share of
-- its author's followers starting at a random place in their list. Only me activities get none.
CREATE UNLOGGED TABLE lt_fr AS SELECT subject, author, row_number() OVER (PARTITION BY subject ORDER BY random())::int AS rn FROM lt_f;
CREATE INDEX ON lt_fr (subject, rn);
CREATE UNLOGGED TABLE lt_fc AS SELECT subject, count(*)::int AS cnt FROM lt_f GROUP BY subject;
CREATE INDEX ON lt_fc (subject);
ANALYZE lt_fr;
ANALYZE lt_fc;
CREATE UNLOGGED TABLE lt_share AS
SELECT {{LIKES}}::float / sum(fc.cnt) AS like_share, {{COMMENTS}} * 0.75 / sum(fc.cnt) AS comment_share
FROM lt_act a JOIN lt_fc fc ON fc.subject = a.author WHERE a.tier <> 'self';
INSERT INTO likes (uri, author_did, subject_uri, subject_cid, created_at, indexed_at, origin)
SELECT pg_temp.uri(fr.author, 'app.activitytracker.feed.like', pg_temp.tid((a.created + g * 60000) * 1024 + a.k % 1024)),
       pg_temp.did(fr.author), a.uri, a.cid, a.created + g * 60000, a.created + g * 60000 + 2000,
       pg_temp.origin(fr.author, a.tier, 'interactions')
FROM (SELECT a.*, fc.cnt, LEAST(fc.cnt, floor(fc.cnt * s.like_share * 2 * random())::int) AS n, floor(random() * fc.cnt)::int AS st
      FROM lt_act a JOIN lt_fc fc ON fc.subject = a.author CROSS JOIN lt_share s WHERE a.tier <> 'self') a
CROSS JOIN LATERAL generate_series(0, a.n - 1) g
JOIN lt_fr fr ON fr.subject = a.author AND fr.rn = ((a.st + g) % a.cnt) + 1
ON CONFLICT DO NOTHING;

-- step: comments
-- Three quarters top-level by the author's followers, a quarter replies in those threads (one level deep, as the indexer keeps them),
-- written for the activity's tier.
INSERT INTO comments (uri, cid, author_did, subject_uri, text, created_at, indexed_at, origin, audience, thread_uri, thread_cid,
                      parent_uri, parent_cid)
SELECT c.uri, 'bafyreiloadtestcom' || c.k || '_' || c.g, pg_temp.did(c.commenter), c.subject, 'Great effort! Comment ' || c.g, c.at,
       c.at + 2000, pg_temp.origin(c.commenter, c.tier, 'interactions'), c.tier, c.uri, NULL,
       NULL, NULL
FROM (SELECT pg_temp.uri(fr.author, 'app.activitytracker.feed.comment', pg_temp.tid((a.created + g * 90000) * 1024 + a.k % 1024)) AS uri,
             a.k, g, fr.author AS commenter, a.uri AS subject, a.created + g * 90000 AS at, a.tier
      FROM (SELECT a.*, fc.cnt, LEAST(fc.cnt, floor(fc.cnt * s.comment_share * 2 * random())::int) AS n,
                   floor(random() * fc.cnt)::int AS st
            FROM lt_act a JOIN lt_fc fc ON fc.subject = a.author CROSS JOIN lt_share s WHERE a.tier <> 'self') a
      CROSS JOIN LATERAL generate_series(0, a.n - 1) g
      JOIN lt_fr fr ON fr.subject = a.author AND fr.rn = ((a.st + g) % a.cnt) + 1) c
ON CONFLICT DO NOTHING;
UPDATE comments SET thread_cid = cid;
CREATE UNLOGGED TABLE lt_roots AS
SELECT row_number() OVER ()::int AS rn, c.uri, c.cid, c.subject_uri, c.created_at, c.audience, a.author, a.k
FROM comments c JOIN lt_act a ON a.uri = c.subject_uri;
CREATE INDEX ON lt_roots (rn);
ANALYZE lt_roots;
ANALYZE comments;
INSERT INTO comments (uri, cid, author_did, subject_uri, text, created_at, indexed_at, origin, audience, thread_uri, thread_cid,
                      parent_uri, parent_cid)
SELECT pg_temp.uri(fr.author, 'app.activitytracker.feed.comment', pg_temp.tid((r.created_at + 600000 + g) * 1024 + 513)),
       'bafyreiloadtestrep' || g, pg_temp.did(fr.author), r.subject_uri, 'Thanks! Reply ' || g, r.created_at + 600000 + g,
       r.created_at + 602000 + g, pg_temp.origin(fr.author, r.audience, 'interactions'),
       r.audience, r.uri, r.cid, r.uri, r.cid
FROM (SELECT g, 1 + floor(random() * (SELECT count(*) FROM lt_roots))::int AS pick, random() AS r
      FROM generate_series(1, ({{COMMENTS}} * 0.25)::int) g) p
JOIN lt_roots r ON r.rn = p.pick
JOIN lt_fc fc ON fc.subject = r.author
JOIN lt_fr fr ON fr.subject = r.author AND fr.rn = 1 + floor(p.r * fc.cnt)::int
ON CONFLICT DO NOTHING;
-- 1% hidden by the activity's athlete.
INSERT INTO comment_hides (uri, origin, author_did, comment_uri, created_at, indexed_at)
SELECT pg_temp.uri(r.author, 'app.activitytracker.feed.commentHide', md5(r.uri)), 'repo', pg_temp.did(r.author), r.uri,
       {{NOW}}, {{NOW}}
FROM lt_roots r WHERE random() < 0.01
ON CONFLICT DO NOTHING;

-- step: gear
-- 60% of athletes have a bike and shoes (public); 30% of their rides and runs list one.
INSERT INTO gear_items (uri, origin, cid, author_did, visibility, item_name, item_type, record, indexed_at)
SELECT pg_temp.uri(i, 'app.activitytracker.gear.item', t.kind || i), 'repo', 'bafyreiloadtestgear' || t.kind || i,
       pg_temp.did(i), 'public', initcap(t.kind) || ' ' || i, t.kind,
       jsonb_build_object('$type', 'app.activitytracker.gear.item', 'name', initcap(t.kind) || ' ' || i, 'type', t.kind,
                          'createdAt', pg_temp.iso({{NOW}} - 700 * 86400000::bigint))::text,
       {{NOW}}
FROM generate_series(1, {{ATHLETES}}) i CROSS JOIN (VALUES ('bike'), ('shoes')) t(kind)
WHERE (i * 2654435761::bigint) % 10 < 6;
INSERT INTO activity_gear (activity_uri, origin, listed_in, gear_uri, sort_index, author_did, visibility)
SELECT a.uri, pg_temp.origin(a.author, a.tier), 'record', g.uri, 0, g.author_did, a.tier
FROM lt_act a
JOIN gear_items g ON g.author_did = pg_temp.did(a.author) AND g.item_type = CASE a.sport WHEN 'ride' THEN 'bike' ELSE 'shoes' END
WHERE a.sport IN ('run', 'ride') AND random() < 0.3;

-- step: segment prefs and brackets
-- 60% of athletes match segments, 3% of those hide from leaderboards, and 30% of them chose bracket boards.
INSERT INTO segment_prefs (did, matching, updated_at, hide_from_leaderboards)
SELECT pg_temp.did(i), true, {{NOW}}, random() < 0.03 FROM generate_series(1, {{ATHLETES}}) i WHERE random() < 0.6 OR i <= 300;
INSERT INTO leaderboard_brackets (did, age_group, weight_class, gender, updated_at)
SELECT did, (ARRAY['0-19', '20-24', '25-34', '35-44', '45-54', '55-64', '65-69'])[1 + floor(random() * 7)::int],
       (ARRAY['0-54', '55-64', '65-74', '75-84', '85-94'])[1 + floor(random() * 5)::int],
       (ARRAY['female', 'male', 'nonBinary'])[1 + floor(random() * 3)::int], {{NOW}}
FROM segment_prefs WHERE random() < 0.3;

-- step: clubs
-- Five clubs: one of 2,500 members, four of 300; the first four show their members, the fifth only to members.
INSERT INTO clubs (did, handle, display_name, search_name, description, join_policy, meta_public, members_shown, unlisted, kind, access,
                   created_at, updated_at)
SELECT 'did:plc:ltclub' || chr(96 + c), 'club' || c || '.clubs.test', 'Club ' || c, 'club ' || c, 'A load-test club', 'open', true, c < 5, false,
       'club', 'full', {{NOW}}, {{NOW}}
FROM generate_series(1, 5) c;
INSERT INTO club_sports (club_did, sport) SELECT 'did:plc:ltclub' || chr(96 + c), s FROM generate_series(1, 5) c, (VALUES ('run'), ('ride')) v(s);
INSERT INTO club_members (club_did, member_did, roles, has_membership, confirmed, joined_at, updated_at)
SELECT 'did:plc:ltclub' || chr(96 + c), pg_temp.did(m), CASE WHEN rn = 1 THEN '["owner"]' ELSE '["member"]' END, true, true, {{NOW}}, {{NOW}}
FROM (SELECT c, m, row_number() OVER (PARTITION BY c ORDER BY m) AS rn
      FROM (SELECT DISTINCT c, 1 + floor(random() * {{ATHLETES}})::int AS m
            FROM generate_series(1, 5) c, LATERAL generate_series(1, CASE WHEN c = 1 THEN 2800 ELSE 320 END) k) d) x;
-- Half the members of the clubs that show members chose to be listed there.
INSERT INTO club_prefs_listed (did, club_did)
SELECT member_did, club_did FROM club_members WHERE club_did < 'did:plc:ltclube' AND random() < 0.5;

-- step: club stat totals
-- What index/ClubStatTotals.kt keeps: day and month totals per athlete and club sport from Public, Followers and Mutuals activities.
INSERT INTO athlete_day_totals (did, sport, epoch_day, distance, moving_time, elevation_gain, activity_count)
SELECT author_did, stat_sport, started_on, sum(distance), sum(moving_time), sum(elevation_gain), count(*)
FROM activities WHERE visibility IN ('public', 'followers', 'mutuals')
GROUP BY author_did, stat_sport, started_on;
INSERT INTO athlete_month_totals (did, sport, month_day, distance, moving_time, elevation_gain, activity_count)
SELECT did, sport, (date_trunc('month', DATE '1970-01-01' + epoch_day::int)::date - DATE '1970-01-01')::bigint, sum(distance),
       sum(moving_time), sum(elevation_gain), sum(activity_count)
FROM athlete_day_totals GROUP BY 1, 2, 3;
INSERT INTO athlete_stat_totals_built (did) SELECT did FROM actors;

-- step: labels
-- The configured labeler took down 30 activities and hid 20 accounts, so the label predicates do real work.
INSERT INTO labels (src, uri, val, cid, cts, expires_at, indexed_at)
SELECT '{{LABELER}}', uri, '!takedown', NULL::text, {{NOW}}, NULL::bigint, {{NOW}} FROM lt_act WHERE author > 300 AND random() < 0.0001
UNION ALL
SELECT '{{LABELER}}', pg_temp.did(i), '!hide', NULL, {{NOW}}, NULL, {{NOW}} FROM generate_series(5001, LEAST(5020, {{ATHLETES}})) i;
