-- Brand accounts (clubs/organization-accounts): operators' decisions on accounts that declare the organization kind brand. Operator
-- data, one row per DID: the domain (the verified handle, lowercased) the decision was made for, approved or declined (a revoke writes
-- declined), who decided and when. A brand counts only while its row is approved for its current verified handle, decided when read.
--
-- To roll back: DROP TABLE brand_reviews;

CREATE TABLE brand_reviews (
    did VARCHAR(255) PRIMARY KEY,
    decided_domain VARCHAR(255) NOT NULL,
    decision VARCHAR(16) NOT NULL,
    decided_by VARCHAR(255) NOT NULL,
    decided_at BIGINT NOT NULL
);
