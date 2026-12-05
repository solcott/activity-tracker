-- identity/handle-verification: when a club's handle is next checked both ways, in epoch milliseconds. Null means due now, so the handle
-- sweep checks every club known before this once soon after the deploy.
ALTER TABLE clubs ADD COLUMN handle_check_due_at BIGINT;
