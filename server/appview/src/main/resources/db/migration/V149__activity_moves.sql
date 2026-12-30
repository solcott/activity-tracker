-- Activities whose athlete moved their start to another moment (feed/time-correction), read from the record and every tier's details, so a
-- row may say more than a viewer may see: race results leave these out, shared activities are compared at both starts, and the athlete
-- alone finds theirs by when they were recorded. None of it is served to anyone else.
CREATE TABLE activity_moves (
    activity_uri  VARCHAR(512) NOT NULL PRIMARY KEY,
    author_did    VARCHAR(255) NOT NULL,
    -- When it was recorded, epoch milliseconds. Null for a combined activity holding a moved recording.
    recorded_at   BIGINT
);
CREATE INDEX activity_moves_author_idx ON activity_moves (author_did, recorded_at);
