-- Athletes' goals (goals/goal-records): goal.goal records from repos and every tier space, placed by origin like gear items (the
-- narrower copy mid-move, the other in record_shadows), served at visibility, their tier. Progress is counted live from activities when
-- read (goals/goal-progress), never stored. Activities are read by author and local start date through activities_author_started_on_idx.
CREATE TABLE goals (
    uri         VARCHAR(512) NOT NULL,
    origin      VARCHAR(512) NOT NULL,
    cid         VARCHAR(255) NOT NULL,
    author_did  VARCHAR(255) NOT NULL,
    visibility  VARCHAR(16)  NOT NULL,
    goal_kind   VARCHAR(32)  NOT NULL,
    first_day   VARCHAR(10)  NOT NULL,
    ended_at    BIGINT,
    created_at  BIGINT       NOT NULL,
    record      TEXT         NOT NULL,
    indexed_at  BIGINT       NOT NULL,
    PRIMARY KEY (uri)
);
CREATE INDEX goals_author_idx ON goals (author_did);

-- The athlete's private notes on their goals' pauses (goal.pauseNote, goals/goal-pauses), from their self space only, keyed by the
-- goal's rkey and served only to them.
CREATE TABLE goal_pause_notes (
    uri         VARCHAR(512) NOT NULL,
    origin      VARCHAR(512) NOT NULL,
    author_did  VARCHAR(255) NOT NULL,
    goal_uri    VARCHAR(512) NOT NULL,
    note        VARCHAR(1000) NOT NULL,
    from_day    VARCHAR(10)  NOT NULL,
    indexed_at  BIGINT       NOT NULL,
    PRIMARY KEY (uri)
);
CREATE INDEX goal_pause_notes_goal_idx ON goal_pause_notes (goal_uri);
CREATE INDEX goal_pause_notes_author_idx ON goal_pause_notes (author_did);
