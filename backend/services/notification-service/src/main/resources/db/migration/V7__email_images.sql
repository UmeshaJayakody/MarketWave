-- The vehicle's photo for an email about one (an ad, a pre-order, a message about an ad).
ALTER TABLE email_queue ADD COLUMN image_url VARCHAR(500);
