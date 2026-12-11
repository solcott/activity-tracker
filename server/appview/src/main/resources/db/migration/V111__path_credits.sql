-- segments/segment-paths: a path's credits for line pieces from other sources than its own (feed.path#credits), AtJson-encoded, keeping
-- only those naming pieces its lines hold and no piece an earlier credit names; null for none. Served in the path view, never queried.
ALTER TABLE paths ADD COLUMN credits TEXT;
