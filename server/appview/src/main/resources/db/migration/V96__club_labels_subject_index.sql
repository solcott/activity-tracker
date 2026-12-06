-- Club label lookups by subject (clubs/club-moderation): a thread's or comment's takedown, an event's, and the labels a page of records
-- carries filter on subject_uri alone, which club_labels_subject_idx (club_did first) can't serve.
CREATE INDEX club_labels_subject_uri_idx ON club_labels (subject_uri);
