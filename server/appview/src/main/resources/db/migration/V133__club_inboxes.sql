-- Who has an invite inbox (clubs/club-records, clubs/club-invites). Each row is one athlete's own announcement (club.notifyInbox) that
-- their org.atgrp.inbox exists; the AppView never reads, joins or syncs the inbox. Told only to a club's managers choosing whom to invite
-- (club.getInboxes), less blocks and accounts not served; deleted with the account.
CREATE TABLE club_inboxes (
    did VARCHAR(255) NOT NULL PRIMARY KEY,
    announced_at BIGINT NOT NULL
);
