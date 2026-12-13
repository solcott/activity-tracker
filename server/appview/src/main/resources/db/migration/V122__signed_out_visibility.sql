-- Athletes who keep their Public activities and posts from people who aren't signed in (profile/signed-out-visibility):
-- signed_out_hidden is their actor.profile's hideWhenSignedOut, bsky_no_unauthenticated whether their app.bsky.actor.profile carries the
-- !no-unauthenticated self-label. Either one hides them from every query without a viewer. bsky_profile_synced_at is when the Bluesky
-- profile was last read from their repo by the backfill (null until then), as bsky_blocks_synced_at is for their Bluesky blocks.
ALTER TABLE actors ADD COLUMN signed_out_hidden BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE actors ADD COLUMN bsky_no_unauthenticated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE actors ADD COLUMN bsky_profile_synced_at BIGINT;
