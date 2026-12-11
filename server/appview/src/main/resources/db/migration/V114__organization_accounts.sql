-- Organization accounts (clubs/organization-accounts, clubs/trail-stewards).
--
-- An account's actor.organization from its repo: its kind and the club it names as its staff. Public, like every repo record.
CREATE TABLE organizations (
    did VARCHAR(255) NOT NULL,
    kind VARCHAR(32) NOT NULL,
    about TEXT,
    contact VARCHAR(2000),
    club_did VARCHAR(255),
    created_at BIGINT NOT NULL,
    indexed_at BIGINT NOT NULL,
    PRIMARY KEY (did)
);
CREATE INDEX organizations_club_idx ON organizations (club_did);

-- The organization account a club's profile names (club.profile#org): the link counts only while that account's record names the club.
ALTER TABLE clubs ADD COLUMN org_did VARCHAR(255);
CREATE INDEX clubs_org_idx ON clubs (org_did);

-- Classes operators set on organizations whose domain carries none (Government, Education); operator data, with who and when.
CREATE TABLE org_classes (
    did VARCHAR(255) NOT NULL,
    org_class VARCHAR(16) NOT NULL,
    set_by VARCHAR(255) NOT NULL,
    set_at BIGINT NOT NULL,
    PRIMARY KEY (did)
);

-- Grants are the organization's: a club-only organization's DID is its club's, so every existing row keeps its value. club_did is now the
-- club the operator confirmed to act for it; grant_role is steward or landManager; a land manager's boundary is a GeoJSON Polygon or MultiPolygon
-- (longitude, latitude), its bounding box in the area columns, in 1e-7 degrees. To roll back: drop the added columns and rename org_did back to club_did in both tables.
ALTER TABLE stewardships RENAME COLUMN club_did TO org_did;
ALTER TABLE stewardships ADD COLUMN club_did VARCHAR(255);
UPDATE stewardships SET club_did = org_did;
ALTER TABLE stewardships ALTER COLUMN club_did SET NOT NULL;
ALTER TABLE stewardships ADD COLUMN grant_role VARCHAR(16) DEFAULT 'steward' NOT NULL;
ALTER TABLE stewardships ADD COLUMN boundary_name VARCHAR(1000);
ALTER TABLE stewardships ADD COLUMN boundary_source VARCHAR(255);
ALTER TABLE stewardships ADD COLUMN boundary TEXT;
ALTER TABLE stewardship_subjects RENAME COLUMN club_did TO org_did;

-- An application's role and, for a land manager, the jurisdiction it names.
ALTER TABLE stewardship_applications ADD COLUMN grant_role VARCHAR(16) DEFAULT 'steward' NOT NULL;
ALTER TABLE stewardship_applications ADD COLUMN jurisdiction VARCHAR(1000);

-- A dataset mapping may name the organization account that sets its status, served on officialStatus while it verifies.
ALTER TABLE official_status_datasets ADD COLUMN org_did VARCHAR(2048);

-- Public jurisdiction boundaries the segment importer stages from boundary datasets (importer.putBoundaries), for operators to pick as a
-- land manager's on the admin site; no view serves them. Its bounding box in 1e-7 degrees, the GeoJSON as staged.
CREATE TABLE boundary_candidates (
    dataset VARCHAR(64) NOT NULL,
    boundary_key VARCHAR(64) NOT NULL,
    revision VARCHAR(64) NOT NULL,
    boundary_name VARCHAR(1000) NOT NULL,
    kind VARCHAR(32) NOT NULL,
    geometry TEXT NOT NULL,
    min_lat INT NOT NULL,
    min_lng INT NOT NULL,
    max_lat INT NOT NULL,
    max_lng INT NOT NULL,
    dataset_title VARCHAR(1000) NOT NULL,
    license VARCHAR(64) NOT NULL,
    attribution VARCHAR(1000),
    staged_at BIGINT NOT NULL,
    PRIMARY KEY (dataset, boundary_key)
);
