-- segments/segment-paths: the importer's segments a path names (feed.path#sections and feed.path#segments), by segment URI, whether or not
-- the segment is indexed yet. A named segment lies on the path once it follows it for a quarter of its length or 1 km. Replaced whenever
-- the path is indexed again, and dropped with it.
CREATE TABLE path_members (
    path_uri VARCHAR(512) NOT NULL,
    segment_uri VARCHAR(512) NOT NULL,
    PRIMARY KEY (path_uri, segment_uri)
);
CREATE INDEX path_members_segment_idx ON path_members (segment_uri);

-- The run segments whose paths are worked out once again under the rules for named segments and excused features, drained by the
-- path-repath worker a batch at a time (each row deleted once done), so it runs once and resumes after a restart.
CREATE TABLE path_repaths (
    segment_uri VARCHAR(512) NOT NULL PRIMARY KEY
);
INSERT INTO path_repaths (segment_uri) SELECT uri FROM segments WHERE kind = 'run';
