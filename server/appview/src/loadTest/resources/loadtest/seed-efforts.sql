-- Segment efforts and tracks, once Seeder has indexed the segments through the real Indexer. Same step format as seed-base.sql.

-- step: efforts
-- Each run or ride of an athlete who matches gets efforts on segments of its sport, popular segments far more often (a power law over a
-- random order), at plausible speeds except 1%. An effort's tier is its activity's.
CREATE UNLOGGED TABLE lt_seg AS
SELECT uri, sport, distance_m, (row_number() OVER (PARTITION BY sport ORDER BY random()) - 1)::int AS idx
FROM segments WHERE status = 'active' AND sport IN ('run', 'ride');
CREATE INDEX ON lt_seg (sport, idx);
ANALYZE lt_seg;
CREATE UNLOGGED TABLE lt_segn AS SELECT sport, count(*)::int AS m FROM lt_seg GROUP BY sport;
-- Imported history has no efforts, so boards stay comparable with runs seeded before imports were.
CREATE UNLOGGED TABLE lt_eff_act AS
SELECT a.* FROM lt_act a JOIN segment_prefs p ON p.did = pg_temp.did(a.author)
WHERE a.sport IN ('run', 'ride') AND p.matching AND a.batch IS NULL;
CREATE UNLOGGED TABLE lt_eff AS
SELECT a.k, a.uri AS activity_uri, a.author, a.sport, a.tier, a.started, a.elapsed, g,
       floor(n.m * power(random(), 2.5))::int AS idx,
       CASE WHEN random() < 0.01 THEN 40.0 ELSE (CASE a.sport WHEN 'run' THEN 2.5 + random() * 2.5 ELSE 5 + random() * 7 END) END AS speed,
       floor(random() * a.elapsed * 0.8)::bigint AS off
FROM lt_eff_act a
JOIN lt_segn n ON n.sport = a.sport
CROSS JOIN LATERAL generate_series(1, 1 + floor(random() * (2.0 * {{EFFORTS}} / (SELECT count(*) FROM lt_eff_act) - 1))::int) g;
ANALYZE lt_eff;
INSERT INTO segment_efforts (id, segment_uri, activity_uri, track_uri, author_did, sport, e_bike, start_offset_s, elapsed_s, visibility,
                             started_on, elevation_gain_m, elevation_loss_m, started_at, fit_m)
SELECT e.activity_uri || ' ' || s.uri || ' ' || e.off, s.uri, e.activity_uri,
       replace(e.activity_uri, 'feed.activity/', 'feed.segmentTrack/'), pg_temp.did(e.author), e.sport, false, e.off,
       GREATEST(1, (s.distance_m / e.speed)::bigint), e.tier,
       to_char(to_timestamp((e.started + e.off * 1000) / 1000.0) AT TIME ZONE 'UTC', 'YYYY-MM-DD'), 10 + e.k % 40, 10 + e.k % 40,
       e.started + e.off * 1000, NULL
FROM lt_eff e JOIN lt_seg s ON s.sport = e.sport AND s.idx = e.idx
ON CONFLICT DO NOTHING;
INSERT INTO segment_tracks (uri, author_did, activity_uri, data_cid, zones_revision, indexed_at, leaderboard_excluded, group_excluded)
SELECT DISTINCT ON (e.activity_uri) replace(e.activity_uri, 'feed.activity/', 'feed.segmentTrack/'), pg_temp.did(e.author),
       e.activity_uri, 'bafkreiloadtesttrack' || e.k, NULL, {{NOW}}, random() < 0.02, false
FROM lt_eff e;
-- The cells each track passes, as the matcher records them (only so the table isn't empty).
INSERT INTO segment_track_cells (track_uri, cell)
SELECT DISTINCT replace(e.activity_uri, 'feed.activity/', 'feed.segmentTrack/'), c.cell
FROM lt_eff e JOIN lt_seg s ON s.sport = e.sport AND s.idx = e.idx JOIN segment_cells c ON c.segment_uri = s.uri
WHERE e.g = 1
ON CONFLICT DO NOTHING;
