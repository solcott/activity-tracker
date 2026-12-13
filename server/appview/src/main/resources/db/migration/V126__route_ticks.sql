-- Climbing routes and ticks (climbing/route-records, climbing/route-ticks).

-- Public feed.route records from repos only, each under its crag (a feed.site of kind crag). The status and duplicate_of are derived by the
-- AppView (proposed, active, duplicate, archived), never read from the record; name_key is the name lower-cased with spacing and
-- punctuation stripped, which duplicates are checked by within one crag; grade_index is the grade's place in its system's scale, null
-- when the scale doesn't hold it.
CREATE TABLE routes (
    uri VARCHAR(512) PRIMARY KEY,
    cid VARCHAR(255) NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    crag_uri VARCHAR(512) NOT NULL,
    crag_cid VARCHAR(255) NOT NULL,
    route_name VARCHAR(1000) NOT NULL,
    name_key VARCHAR(1000) NOT NULL,
    route_style VARCHAR(32) NOT NULL,
    grade VARCHAR(16),
    grade_system VARCHAR(32),
    grade_index INTEGER,
    length_m INTEGER,
    pitches INTEGER,
    status VARCHAR(16) NOT NULL,
    duplicate_of VARCHAR(512),
    record TEXT NOT NULL,
    first_indexed_at BIGINT NOT NULL,
    indexed_at BIGINT NOT NULL
);
CREATE INDEX routes_crag ON routes (crag_uri, status);
CREATE INDEX routes_author ON routes (author_did);
CREATE INDEX routes_duplicate_of ON routes (duplicate_of);
CREATE INDEX routes_name_key ON routes (crag_uri, name_key);

-- A creator's new routes, for the daily limit; a delete doesn't touch it, and the segment importer isn't counted.
CREATE TABLE route_creations (
    author_did VARCHAR(255) NOT NULL,
    route_uri VARCHAR(512) NOT NULL,
    created_at BIGINT NOT NULL
);
CREATE INDEX route_creations_author ON route_creations (author_did, created_at);

-- An activity's ticks by origin, as its best efforts are: from the activity record (listed_in record, at the activity's tier) or a
-- details record (listed_in details, at its tier space's), served only to viewers the row's visibility and its activity's admit.
CREATE TABLE route_ticks (
    activity_uri VARCHAR(512) NOT NULL,
    origin VARCHAR(512) NOT NULL,
    listed_in VARCHAR(16) NOT NULL,
    tick_index INTEGER NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    route_uri VARCHAR(512) NOT NULL,
    route_cid VARCHAR(255) NOT NULL,
    tick_result VARCHAR(32) NOT NULL,
    is_send BOOLEAN NOT NULL,
    felt_grade VARCHAR(16),
    note TEXT,
    visibility VARCHAR(16) NOT NULL,
    PRIMARY KEY (activity_uri, origin, listed_in, tick_index)
);
CREATE INDEX route_ticks_route_visibility ON route_ticks (route_uri, visibility);
CREATE INDEX route_ticks_route_author ON route_ticks (route_uri, author_did);
CREATE INDEX route_ticks_author_send ON route_ticks (author_did, is_send);
