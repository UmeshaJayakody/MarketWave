-- Trip planner operators and travellers (rental-service's trips).
ALTER TABLE notifications DROP CONSTRAINT chk_notifications_category;
ALTER TABLE notifications ADD CONSTRAINT chk_notifications_category
    CHECK (category IN ('ACCOUNT', 'LISTINGS', 'SAVED_SEARCHES', 'MESSAGES', 'PAYMENTS', 'AUCTIONS', 'RESERVATIONS',
                        'WANTED', 'STATIONS', 'RENTALS', 'TRIPS'));
