-- OpenStreetMap amenities (places/amenities): public reference data the segment importer stages per region with importer.putAmenities and
-- importer.finishAmenities, in no repo, with no author and nothing about any athlete. One row per dataset (the region), OSM element and
-- kind; revision is the import run that last staged it, which finishAmenities keeps and drops the dataset's others. cell is the position's
-- 0.01 degree cell (SegmentCells.cellOf), details the known tags as feed.defs#amenityDetails JSON. A key in two regions' extracts is stored
-- under each and served once.
CREATE TABLE amenities (
    dataset VARCHAR(64) NOT NULL,
    revision VARCHAR(64) NOT NULL,
    osm_key VARCHAR(32) NOT NULL,
    kind VARCHAR(32) NOT NULL,
    amenity_name VARCHAR(1000),
    lat_e7 INTEGER NOT NULL,
    lng_e7 INTEGER NOT NULL,
    cell BIGINT NOT NULL,
    details TEXT,
    data_source VARCHAR(1000) NOT NULL,
    license VARCHAR(64) NOT NULL,
    imported_at BIGINT NOT NULL,
    PRIMARY KEY (dataset, osm_key, kind)
);
CREATE INDEX amenities_cell ON amenities (cell);
CREATE INDEX amenities_position ON amenities (lat_e7, lng_e7);
CREATE INDEX amenities_revision ON amenities (dataset, revision);
