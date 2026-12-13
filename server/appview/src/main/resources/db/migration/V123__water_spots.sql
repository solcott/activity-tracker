-- Water spots (sites/water-spots): a spot report's water temperature, in tenths of a degree Celsius, and the seconds a board session's
-- track spent inside the surf spot it visits by dwell.
ALTER TABLE site_reports ADD COLUMN water_temp INTEGER;
ALTER TABLE site_visits ADD COLUMN inside_s BIGINT;
