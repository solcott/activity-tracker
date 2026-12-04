-- Club feeds order member activities by start time across authors: walking this index backward stops after a page that passes the
-- privacy checks, instead of checking every member activity first (docs/perf/appview-read-path.md, problem 5).
CREATE INDEX activities_started_idx ON activities (started_at, uri);
