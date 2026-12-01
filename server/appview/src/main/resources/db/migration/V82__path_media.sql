-- A trail's official description and photo (segments/path-media), from the segment importer's feed.path records only. Public data,
-- credited to its source. Only the photo's blob reference is kept, never its bytes; /img/media redirects it to the importer's PDS.
ALTER TABLE paths ADD COLUMN description TEXT;
ALTER TABLE paths ADD COLUMN description_attribution VARCHAR(1000);
ALTER TABLE paths ADD COLUMN description_license VARCHAR(64);
ALTER TABLE paths ADD COLUMN photo_cid VARCHAR(255);
ALTER TABLE paths ADD COLUMN photo_alt VARCHAR(1000);
ALTER TABLE paths ADD COLUMN photo_width INTEGER;
ALTER TABLE paths ADD COLUMN photo_height INTEGER;
ALTER TABLE paths ADD COLUMN photo_attribution VARCHAR(1000);
ALTER TABLE paths ADD COLUMN photo_license VARCHAR(64);

CREATE INDEX paths_photo_idx ON paths (author_did, photo_cid);
