-- The sports an athlete lists on their profile (actor.profile sports, public), as a JSON array of tokens, and when their profile record
-- says it was created (createdAt, epoch millis), served as profileView sports and createdAt. Both are public record fields.
ALTER TABLE actors ADD COLUMN sports TEXT;
ALTER TABLE actors ADD COLUMN profile_created_at BIGINT;
