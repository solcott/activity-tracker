-- Lap tracks (segments/lap-tracks): a track segment's type (public, from its record; null for every other kind), and on its efforts the
-- laps counted and the fastest lap in milliseconds (effort data, served only with the effort at its tier; null for every other segment).
-- Boards rank rank_ms: a run's elapsed_s * 1000, a ranked track's best lap down to the tenth, so existing boards keep their order. The
-- importer's staged candidates keep a track's type too.
--
-- To roll back: DROP INDEX segment_board_efforts_rank_idx; CREATE INDEX segment_board_efforts_elapsed_idx ON segment_board_efforts
-- (segment_uri, board, elapsed_s); ALTER TABLE segment_board_efforts DROP COLUMN rank_ms; ALTER TABLE segment_efforts DROP COLUMN
-- best_lap_ms; ALTER TABLE segment_efforts DROP COLUMN lap_count; ALTER TABLE segments DROP COLUMN track_type; ALTER TABLE
-- segment_candidates DROP COLUMN track_type;

ALTER TABLE segments ADD COLUMN track_type VARCHAR(16);
ALTER TABLE segment_candidates ADD COLUMN track_type VARCHAR(16);
ALTER TABLE segment_efforts ADD COLUMN lap_count INTEGER;
ALTER TABLE segment_efforts ADD COLUMN best_lap_ms BIGINT;
ALTER TABLE segment_board_efforts ADD COLUMN rank_ms BIGINT NOT NULL DEFAULT 0;
UPDATE segment_board_efforts SET rank_ms = elapsed_s * 1000;
DROP INDEX segment_board_efforts_elapsed_idx;
CREATE INDEX segment_board_efforts_rank_idx ON segment_board_efforts (segment_uri, board, rank_ms);
