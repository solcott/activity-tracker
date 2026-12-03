-- Club stats (clubs/club-stats). Each activity's club sport, from its sport and sub-sport (ClubStatSport); the app fills it for rows indexed
-- before this. Each athlete's totals of the activities that count in club stats, per club sport and local day, and per month (keyed by the
-- epoch day of the month's first day), recomputed from activities whenever theirs change, never served alone. Which athletes' totals have
-- been built once from their activities. And an athlete's club stats choices (actor.clubPrefs), from their self space only.
ALTER TABLE activities ADD COLUMN stat_sport VARCHAR(16);
CREATE TABLE athlete_day_totals (
    did VARCHAR(255) NOT NULL,
    sport VARCHAR(16) NOT NULL,
    epoch_day BIGINT NOT NULL,
    distance BIGINT NOT NULL,
    moving_time BIGINT NOT NULL,
    elevation_gain BIGINT NOT NULL,
    activity_count INTEGER NOT NULL,
    PRIMARY KEY (did, sport, epoch_day)
);
CREATE TABLE athlete_month_totals (
    did VARCHAR(255) NOT NULL,
    sport VARCHAR(16) NOT NULL,
    month_day BIGINT NOT NULL,
    distance BIGINT NOT NULL,
    moving_time BIGINT NOT NULL,
    elevation_gain BIGINT NOT NULL,
    activity_count INTEGER NOT NULL,
    PRIMARY KEY (did, sport, month_day)
);
CREATE TABLE athlete_stat_totals_built (
    did VARCHAR(255) NOT NULL PRIMARY KEY
);
ALTER TABLE club_prefs ADD COLUMN stats_hidden BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE club_prefs_stats_hidden (
    did VARCHAR(255) NOT NULL,
    club_did VARCHAR(255) NOT NULL,
    PRIMARY KEY (did, club_did)
);
CREATE INDEX club_prefs_stats_hidden_club_idx ON club_prefs_stats_hidden (club_did);
CREATE INDEX activities_author_started_on_idx ON activities (author_did, started_on);
