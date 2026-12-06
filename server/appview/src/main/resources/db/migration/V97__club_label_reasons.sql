-- Why a club labeled something (clubs/club-moderation): the reason most reporters gave and the rule the moderator named, from the
-- app.activitytracker.club.labelReason the club writes beside its label record's own fields, for the labeled record's author's notice.
ALTER TABLE club_labels ADD COLUMN reason_type VARCHAR(128);
ALTER TABLE club_labels ADD COLUMN rule_title VARCHAR(640);
