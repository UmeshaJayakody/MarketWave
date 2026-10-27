-- Opening hours become minutes after midnight (0 to 1439). As TIME values they went through
-- the UTC JDBC time zone every service uses, which moved them by the server's offset (08:00 in
-- Colombo was stored as 02:30); a number of minutes has no time zone to convert.
ALTER TABLE station_hours DROP CONSTRAINT chk_station_hours;
ALTER TABLE station_hours
    ALTER COLUMN opens TYPE INTEGER USING (EXTRACT(HOUR FROM opens) * 60 + EXTRACT(MINUTE FROM opens))::INTEGER,
    ALTER COLUMN closes TYPE INTEGER USING (EXTRACT(HOUR FROM closes) * 60 + EXTRACT(MINUTE FROM closes))::INTEGER;
ALTER TABLE station_hours ADD CONSTRAINT chk_station_hours CHECK (opens >= 0 AND opens < closes AND closes < 1440);
