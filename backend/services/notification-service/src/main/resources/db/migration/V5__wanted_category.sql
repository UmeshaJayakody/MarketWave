-- Vehicles matched or offered to buyers' wanted requests (search-service).
ALTER TABLE notifications DROP CONSTRAINT chk_notifications_category;
ALTER TABLE notifications ADD CONSTRAINT chk_notifications_category
    CHECK (category IN ('ACCOUNT', 'LISTINGS', 'SAVED_SEARCHES', 'MESSAGES', 'PAYMENTS', 'AUCTIONS', 'RESERVATIONS',
                        'WANTED'));
