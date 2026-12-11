-- The activities that met goals whose athletes chose to say so (goal.goal's sayWhenMet, goals/goal-met-marks): one row per met period,
-- derived from the athlete's own progress (Only me activities included) and replaced whenever an activity, goal or take-down of theirs
-- changes. Served with the activity, to whoever may see it, only as kind, measure and period: never the goal's URI, target or progress,
-- which stay at the goal's own tier.
CREATE TABLE goal_met_marks (
    goal_uri      VARCHAR(512) NOT NULL,
    period_start  VARCHAR(10)  NOT NULL,
    author_did    VARCHAR(255) NOT NULL,
    activity_uri  VARCHAR(512) NOT NULL,
    goal_kind     VARCHAR(32)  NOT NULL,
    goal_measure  VARCHAR(32),
    goal_every    VARCHAR(16),
    PRIMARY KEY (goal_uri, period_start)
);
CREATE INDEX goal_met_marks_activity_idx ON goal_met_marks (activity_uri);
CREATE INDEX goal_met_marks_author_idx ON goal_met_marks (author_did);
