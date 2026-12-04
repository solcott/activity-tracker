-- How many notices (`notifySpaceUpdate`, `notifySpace`) a space has had, so a sync can tell one arrived while it ran, in whichever process
-- answered it (dev/appview-roles).
ALTER TABLE space_sync ADD COLUMN notices INTEGER DEFAULT 0 NOT NULL;
