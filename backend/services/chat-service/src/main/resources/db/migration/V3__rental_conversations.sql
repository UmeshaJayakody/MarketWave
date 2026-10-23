-- A conversation is about an ad, or about a vehicle for rent (rental-service): ad_id holds the
-- ad's or the rental vehicle's ID, and one buyer has one conversation per subject.
ALTER TABLE conversations ADD COLUMN subject_type VARCHAR(10) NOT NULL DEFAULT 'AD';
ALTER TABLE conversations ADD CONSTRAINT chk_conversations_subject CHECK (subject_type IN ('AD', 'RENTAL'));
ALTER TABLE conversations DROP CONSTRAINT uq_conversations_ad_buyer;
ALTER TABLE conversations ADD CONSTRAINT uq_conversations_subject_buyer UNIQUE (subject_type, ad_id, buyer_id);
