-- Athletes' AI preferences (privacy/ai-preference): their public community.lexicon.preference.ai records, indexed from repos only and
-- only for accounts the AppView already has. One row per record: its scope (a collection's NSID, or 'self' for the account-wide
-- default at rkey self; a record scoped to one AI consumer isn't kept) and the four uses, each null where it declares nothing.
-- Deleted with the record and the account.
CREATE TABLE ai_preferences (
    uri VARCHAR(512) NOT NULL PRIMARY KEY,
    did VARCHAR(255) NOT NULL,
    scope VARCHAR(317) NOT NULL,
    training BOOLEAN,
    inference BOOLEAN,
    synthetic_content BOOLEAN,
    embedding BOOLEAN,
    updated_at BIGINT NOT NULL,
    indexed_at BIGINT NOT NULL
);
CREATE INDEX ai_preferences_did_scope ON ai_preferences (did, scope);
