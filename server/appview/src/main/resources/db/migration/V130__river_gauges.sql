-- Whitewater sections' flow gauges (segments/whitewater-sections): public USGS data about rivers, nothing about any athlete. A river path's
-- record names its gauge and runnable range, kept on paths; GaugePoller polls the gauges those paths link and keeps each one's readings of
-- the last 24 hours. Flow is whole litres per second.
ALTER TABLE paths ADD COLUMN river_usgs_site VARCHAR(32);
ALTER TABLE paths ADD COLUMN river_runnable_from_lps BIGINT;
ALTER TABLE paths ADD COLUMN river_runnable_to_lps BIGINT;
CREATE INDEX paths_river_usgs_site ON paths (river_usgs_site);

-- One row per gauge an indexed river path links: its USGS name and when it was read, when it is next polled, failed polls since the last
-- success (which double the wait up to 4 intervals) and the last success.
CREATE TABLE river_gauges (
    usgs_site VARCHAR(32) NOT NULL PRIMARY KEY,
    gauge_name VARCHAR(1000),
    name_read_at BIGINT,
    next_poll_at BIGINT NOT NULL,
    failures INTEGER DEFAULT 0 NOT NULL,
    last_success_at BIGINT
);

CREATE TABLE river_gauge_readings (
    usgs_site VARCHAR(32) NOT NULL,
    observed_at BIGINT NOT NULL,
    flow_lps BIGINT NOT NULL,
    PRIMARY KEY (usgs_site, observed_at)
);
CREATE INDEX river_gauge_readings_observed ON river_gauge_readings (observed_at);
