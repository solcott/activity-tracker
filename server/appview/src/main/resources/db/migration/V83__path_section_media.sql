-- A trail section's official description and photo (segments/path-media), from the agency trail folded into it, read from the segment
-- importer's feed.path records only. Public data, credited to its source. One row per section with media, by its place in the record
-- (path_section_segments.section_order). Only the photo's blob reference is kept; /img/media redirects it to the importer's PDS.
-- Replaced whenever the path is indexed again, and dropped with it.
CREATE TABLE path_section_media (
    path_uri VARCHAR(512) NOT NULL,
    section_order INT NOT NULL,
    author_did VARCHAR(255) NOT NULL,
    description TEXT,
    description_attribution VARCHAR(1000),
    description_license VARCHAR(64),
    photo_cid VARCHAR(255),
    photo_alt VARCHAR(1000),
    photo_width INTEGER,
    photo_height INTEGER,
    photo_attribution VARCHAR(1000),
    photo_license VARCHAR(64),
    PRIMARY KEY (path_uri, section_order)
);

CREATE INDEX path_section_media_photo_idx ON path_section_media (author_did, photo_cid);
