-- Sites of every kind (sites/site-kinds): the dive-site tables become the site tables, keeping every row and index. A site row now says
-- its kind (only dive is known yet, so every row is one) and the collection its record is in: a feed.site, or a feed.diveSite not yet
-- moved (sites/site-moves). Its record column holds the record as a feed.site of its kind, whichever collection it was read from.
ALTER TABLE dive_sites RENAME TO sites;
ALTER TABLE dive_site_cells RENAME TO site_cells;
ALTER TABLE dive_site_creations RENAME TO site_creations;
ALTER TABLE dive_site_visits RENAME TO site_visits;

ALTER TABLE sites ADD COLUMN kind VARCHAR(32) NOT NULL DEFAULT 'dive';
ALTER TABLE sites ADD COLUMN collection VARCHAR(128) NOT NULL DEFAULT 'app.activitytracker.feed.diveSite';
CREATE INDEX sites_kind_status_idx ON sites (kind, status);

-- A visit's conditions (min_temperature, visibility_cm, max_depth_cm) are a dive's alone, and null for a visit to a site of any other
-- kind; dive_tier, the tier they are served at, is then the visit's own tier, so it stays NOT NULL.

-- A feed.diveSite moved to a feed.site under the same rkey in its creator's repo (sites/site-moves): the old URI, which lookups resolve to
-- the new one, and when the move was indexed. The later delete of the old record removes nothing and hands nothing off.
CREATE TABLE site_moves (
    old_uri VARCHAR(512) PRIMARY KEY,
    new_uri VARCHAR(512) NOT NULL,
    moved_at BIGINT NOT NULL
);
CREATE INDEX site_moves_new_idx ON site_moves (new_uri);

-- A handed-off site's kind (sites/site-handoffs), which the importer republishes it as; null for a segment, and for a site handed off
-- before sites had kinds, which was a dive site.
ALTER TABLE subject_handoffs ADD COLUMN site_kind VARCHAR(32);
