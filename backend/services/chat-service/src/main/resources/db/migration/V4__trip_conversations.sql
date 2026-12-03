-- Conversations about a trip bus too: ad_id holds the bus's ID (rental-service's trip planner).
ALTER TABLE conversations DROP CONSTRAINT chk_conversations_subject;
ALTER TABLE conversations ADD CONSTRAINT chk_conversations_subject CHECK (subject_type IN ('AD', 'RENTAL', 'TRIP'));
