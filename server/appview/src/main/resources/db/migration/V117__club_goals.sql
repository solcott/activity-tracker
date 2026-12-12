-- Club goals (goals/club-goals): a club's app.activitytracker.club.goal records, from the club's own copy of its club space only. Progress
-- is never stored: it is summed live from athlete_day_totals over the goal's span for each viewer (api/ClubGoalViews.kt).
--
-- target_at_end is the target the record had once its span passed, frozen there, so a later rewrite can't turn a miss into a met.
CREATE TABLE club_goals (
    uri             VARCHAR(512)  NOT NULL,
    club_did        VARCHAR(255)  NOT NULL,
    rkey            VARCHAR(64)   NOT NULL,
    cid             VARCHAR(255)  NOT NULL,
    goal_name       VARCHAR(1000) NOT NULL,
    measure         VARCHAR(32)   NOT NULL,
    sport           VARCHAR(16),
    target          BIGINT        NOT NULL,
    target_at_end   BIGINT,
    start_day       BIGINT        NOT NULL,
    end_day         BIGINT        NOT NULL,
    ended_at        BIGINT,
    created_at      BIGINT        NOT NULL,
    record          TEXT          NOT NULL,
    indexed_at      BIGINT        NOT NULL,
    PRIMARY KEY (uri)
);
CREATE INDEX club_goals_club_idx ON club_goals (club_did, end_day);

-- The club goal a club-kind goal.goal follows, so the AppView finds who joined it (a count only) and each member's own joined goal.
ALTER TABLE goals ADD COLUMN club_goal_uri VARCHAR(512);
CREATE INDEX goals_club_goal_idx ON goals (club_goal_uri);
